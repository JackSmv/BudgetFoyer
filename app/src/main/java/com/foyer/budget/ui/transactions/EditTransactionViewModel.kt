package com.foyer.budget.ui.transactions

import com.foyer.budget.data.SubCategory
import com.foyer.budget.data.CategoryKind
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foyer.budget.data.BudgetAlert
import com.foyer.budget.data.BudgetRepository
import com.foyer.budget.data.Catalog
import com.foyer.budget.data.ConflictVersion
import com.foyer.budget.data.parseConflictVersions
import com.foyer.budget.data.Member
import com.foyer.budget.data.Transaction
import com.foyer.budget.data.TransactionType
import com.foyer.budget.data.key
import com.foyer.budget.data.newUid
import com.foyer.budget.data.toYearMonth
import com.foyer.budget.data.yearMonth
import com.foyer.budget.ui.components.centsToInput
import com.foyer.budget.ui.components.parseMoneyToCents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

data class EditForm(
    val id: Long = 0,
    /** Identifiant global conservé lors d'une modification (synchronisation). */
    val uid: String = newUid(),
    val type: TransactionType = TransactionType.EXPENSE,
    val amount: String = "",
    val categoryId: Long? = null,
    val subCategoryId: Long? = null,
    /** Charges fixes ou variables choisies (null : déduit de la catégorie, sinon charges fixes). */
    val expenseKind: CategoryKind? = null,
    val memberId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    /**
     * Vrai si l'opération est imputée au mois qui suit sa date :
     * « Déjà consommé » pour une dépense, « salaire anticipé » pour un revenu.
     */
    val nextMonth: Boolean = false,
    val note: String = "",
    /** L'opération est actuellement un brouillon (non comptabilisé). */
    val draft: Boolean = false,
    val syncRev: Long = 0,
    /** Conflits fusionnés non rectifiés ; passe à 0 quand l'utilisateur les a résolus. */
    val conflictCount: Int = 0,
    val conflictDetails: String? = null,
) {
    val isNew get() = id == 0L
    /** Proposer « brouillon / comptabiliser » plutôt qu'un simple « enregistrer ». */
    val canBeDraft get() = isNew || draft
    val amountCents get() = parseMoneyToCents(amount)
    val isValid get() = (amountCents ?: 0) > 0
    val budgetMonth: YearMonth get() = date.yearMonth.let { if (nextMonth) it.plusMonths(1) else it }
}

/**
 * Date proposée pour une nouvelle opération du mois budgétaire [selected] :
 * aujourd'hui pour le mois en cours ou le mois prochain (dépense « déjà consommée »), sinon le 1er du mois.
 */
fun defaultDateFor(selected: YearMonth, today: LocalDate = LocalDate.now()): LocalDate = when (selected) {
    today.yearMonth, today.yearMonth.plusMonths(1) -> today
    else -> selected.atDay(1)
}

class EditTransactionViewModel(
    savedStateHandle: SavedStateHandle,
    private val repo: BudgetRepository,
) : ViewModel() {

    private val _form = MutableStateFlow(EditForm())
    val form: StateFlow<EditForm> = _form.asStateFlow()

    val catalog: StateFlow<Catalog> =
        repo.catalog.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Catalog())
    val members: StateFlow<List<Member>> =
        repo.members().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val payday: Int get() = repo.settings.payday.value

    init {
        val id = savedStateHandle.get<Long>("id") ?: -1L
        if (id > 0) {
            viewModelScope.launch {
                repo.getTransaction(id)?.let { t ->
                    _form.value = EditForm(
                        id = t.id, uid = t.uid, type = t.type, amount = centsToInput(t.amountCents),
                        categoryId = t.categoryId, subCategoryId = t.subCategoryId, memberId = t.memberId,
                        date = t.date, nextMonth = t.budgetMonth.toYearMonth() != t.date.yearMonth, note = t.note,
                        draft = t.draft,
                        syncRev = t.syncRev,
                        conflictCount = t.conflictCount,
                        conflictDetails = t.conflictDetails,
                    )
                }
            }
        } else {
            val date = defaultDateFor(repo.selectedMonth.value)
            _form.value = EditForm(date = date, nextMonth = defaultNextMonth(TransactionType.EXPENSE, date))
            // Ouvert depuis un budget : intitulé, montant restant et description déjà remplis.
            val subId = savedStateHandle.get<Long>("sub") ?: -1L
            if (subId > 0) {
                val amount = savedStateHandle.get<Long>("amount") ?: -1L
                viewModelScope.launch {
                    val sub = repo.catalog.first().sub(subId) ?: return@launch
                    val note = repo.budgets(repo.selectedMonth.value).first()
                        .firstOrNull { it.subCategoryId == subId }?.description.orEmpty()
                    _form.update {
                        it.copy(
                            categoryId = sub.categoryId, subCategoryId = sub.id,
                            amount = if (amount > 0) centsToInput(amount) else it.amount,
                            note = note,
                        )
                    }
                }
            }
        }
    }

    /** Proposition par défaut pour une nouvelle opération. */
    private fun defaultNextMonth(type: TransactionType, date: LocalDate): Boolean = when (type) {
        // Un salaire reçu à partir du jour de paie est celui du mois suivant.
        TransactionType.INCOME -> date.dayOfMonth >= payday
        // Une dépense saisie alors qu'on regarde le mois suivant puise dans ce salaire.
        TransactionType.EXPENSE -> date.yearMonth.plusMonths(1) == repo.selectedMonth.value
    }

    private val _alert = MutableStateFlow<BudgetAlert?>(null)
    /** Alerte de plafond à confirmer avant d'enregistrer. */
    val alert: StateFlow<BudgetAlert?> = _alert.asStateFlow()

    fun dismissAlert() { _alert.value = null }

    fun update(transform: (EditForm) -> EditForm) = _form.update(transform)

    fun setType(type: TransactionType) = _form.update {
        if (it.type == type) it
        else it.copy(
            type = type, categoryId = null, subCategoryId = null, expenseKind = null,
            nextMonth = if (it.isNew) defaultNextMonth(type, it.date) else it.nextMonth,
        )
    }

    fun selectCategory(categoryId: Long) = _form.update {
        if (it.categoryId == categoryId) it.copy(categoryId = null, subCategoryId = null)
        else it.copy(categoryId = categoryId, subCategoryId = null)
    }

    /** Versions du conflit, telles qu'elles étaient à l'ouverture (pour la rectification). */
    val conflictVersions: List<ConflictVersion>
        get() = parseConflictVersions(_form.value.conflictDetails)

    /** Garde une des versions en conflit (montant et description) et marque le conflit comme résolu. */
    fun keepVersion(v: ConflictVersion) = _form.update {
        it.copy(
            amount = v.amountCents?.let(::centsToInput) ?: it.amount,
            note = v.description,
            conflictCount = 0,
        )
    }

    /** Conserve les valeurs actuelles (somme, descriptions fusionnées ou corrigées à la main). */
    fun markResolved() = _form.update { it.copy(conflictCount = 0) }

    /** Charges fixes / variables : la sélection en cours est retirée si elle n'est pas de ce type. */
    fun selectKind(kind: CategoryKind) = _form.update {
        val current = catalog.value.category(it.categoryId)?.kind
        if (current == null || current == kind) it.copy(expenseKind = kind)
        else it.copy(expenseKind = kind, categoryId = null, subCategoryId = null)
    }

    /** Choisir un intitulé sélectionne directement sa catégorie ; le retoucher le désélectionne. */
    fun selectSub(sub: SubCategory) = _form.update {
        if (it.subCategoryId == sub.id) it.copy(subCategoryId = null, categoryId = null)
        else it.copy(subCategoryId = sub.id, categoryId = sub.categoryId)
    }

    /**
     * Validation de la saisie : si la dépense approche (≥ 80 %), atteint ou dépasse le plafond
     * de l'intitulé, une alerte est affichée d'abord ; [force] enregistre malgré l'alerte.
     * [asDraft] : enregistre en brouillon (pas d'alerte, hors totaux et budgets).
     */
    fun save(onDone: () -> Unit, force: Boolean = false, asDraft: Boolean = false) {
        val f = _form.value
        val cents = f.amountCents ?: return
        viewModelScope.launch {
            if (!asDraft && !force && f.type == TransactionType.EXPENSE && f.subCategoryId != null) {
                val alert = repo.budgetAlertFor(f.subCategoryId, f.budgetMonth, cents, f.id)
                if (alert != null) {
                    _alert.value = alert
                    return@launch
                }
            }
            _alert.value = null
            repo.saveTransaction(
                Transaction(
                    id = f.id, uid = f.uid, amountCents = cents, type = f.type,
                    categoryId = f.categoryId, subCategoryId = f.subCategoryId, memberId = f.memberId,
                    date = f.date, budgetMonth = f.budgetMonth.key(),
                    preConsumed = f.type == TransactionType.EXPENSE && f.nextMonth,
                    note = f.note.trim(),
                    draft = asDraft,
                    syncRev = f.syncRev,
                    conflictCount = f.conflictCount,
                    conflictDetails = f.conflictDetails.takeIf { f.conflictCount > 0 },
                )
            )
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        val id = _form.value.id
        if (id == 0L) return
        viewModelScope.launch {
            repo.deleteTransaction(id)
            onDone()
        }
    }
}
