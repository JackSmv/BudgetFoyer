package com.foyer.budget.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.util.UUID

/** Identifiant global, identique sur tous les appareils (sert à la synchronisation). */
fun newUid(): String = UUID.randomUUID().toString()

enum class TransactionType { EXPENSE, INCOME }

/** Type de catégorie : les dépenses sont soit fixes, soit variables. */
enum class CategoryKind(val label: String) {
    FIXED("Charges fixes"),
    VARIABLE("Charges variables"),
    INCOME("Revenus");

    val transactionType: TransactionType
        get() = if (this == INCOME) TransactionType.INCOME else TransactionType.EXPENSE

    companion object {
        val expenseKinds = listOf(FIXED, VARIABLE)
    }
}

@Entity(tableName = "categories", indices = [Index(value = ["uid"], unique = true)])
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: CategoryKind,
    val colorArgb: Long,
    val position: Int = 0,
    @ColumnInfo(defaultValue = "") val uid: String = newUid(),
    /** Clé de l'icône (voir CategoryIcons), partagée par toutes ses sous-catégories ; vide = initiale. */
    @ColumnInfo(defaultValue = "") val icon: String = "",
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
)

/** Intitulé précis (ex. « Loyer ») rattaché à une catégorie (ex. « Logement & énergie »). */
@Entity(
    tableName = "sub_categories",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("categoryId"), Index(value = ["uid"], unique = true)],
)
data class SubCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val position: Int = 0,
    @ColumnInfo(defaultValue = "") val uid: String = newUid(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
    /**
     * Intitulé d'épargne : ses opérations sont des dépenses comme les autres (l'argent mis de côté est
     * considéré comme déjà dépensé), mais elles sont aussi suivies et cumulées à part.
     */
    @ColumnInfo(defaultValue = "0") val isSavings: Boolean = false,
)

/** Membre du foyer (qui a payé / qui a reçu). */
@Entity(tableName = "members", indices = [Index(value = ["uid"], unique = true)])
data class Member(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "") val uid: String = newUid(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(SubCategory::class, ["id"], ["subCategoryId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(Member::class, ["id"], ["memberId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [
        Index("categoryId"), Index("subCategoryId"), Index("memberId"), Index("budgetMonth"),
        Index(value = ["uid"], unique = true),
    ],
)
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Montant en centimes, toujours positif ; le sens est donné par [type]. */
    val amountCents: Long,
    val type: TransactionType,
    val categoryId: Long?,
    val subCategoryId: Long?,
    val memberId: Long?,
    /** Date réelle de l'opération. */
    val date: LocalDate,
    /**
     * Mois budgétaire auquel l'opération est imputée ("yyyy-MM").
     * Habituellement le mois de [date] ; le mois suivant pour un salaire arrivé en avance
     * ou une dépense « déjà consommée » sur ce salaire.
     */
    val budgetMonth: String,
    /** Dépense faite avant le début du mois avec le salaire de ce mois (« Déjà consommé »). */
    val preConsumed: Boolean = false,
    val note: String = "",
    /** Brouillon : visible dans Opérations mais exclu des totaux et budgets tant qu'il n'est pas comptabilisé. */
    @ColumnInfo(defaultValue = "0") val draft: Boolean = false,
    /**
     * Colonne héritée de l'ancienne option « payée avec une épargne » (supprimée) : conservée dans la base
     * et la feuille pour ne pas modifier leur structure, elle n'est plus lue par aucun calcul.
     */
    val savingsSubId: Long? = null,
    /** Révision serveur de la version connue (sert à détecter les conflits). */
    @ColumnInfo(defaultValue = "0") val syncRev: Long = 0,
    /** Nombre de conflits fusionnés non encore rectifiés (0 = aucun). */
    @ColumnInfo(defaultValue = "0") val conflictCount: Int = 0,
    /** Versions en conflit (JSON : appareil, date, montant, description). */
    val conflictDetails: String? = null,
    @ColumnInfo(defaultValue = "") val uid: String = newUid(),
    /** Heure de la dernière modification (ms) et appareil qui l'a faite. */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
)

/** Plafond mensuel pour une sous-catégorie. [yearMonth] au format "yyyy-MM". */
@Entity(
    tableName = "budgets",
    primaryKeys = ["subCategoryId", "yearMonth"],
    foreignKeys = [
        ForeignKey(SubCategory::class, ["id"], ["subCategoryId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class Budget(
    val subCategoryId: Long,
    val yearMonth: String,
    val limitCents: Long,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0,
    val updatedBy: String? = null,
    @ColumnInfo(defaultValue = "") val description: String = "",
    @ColumnInfo(defaultValue = "0") val syncRev: Long = 0,
    @ColumnInfo(defaultValue = "0") val conflictCount: Int = 0,
    val conflictDetails: String? = null,
)

/**
 * File d'attente des modifications locales pas encore envoyées à Google Sheets.
 * Une seule entrée par ligne modifiée : la plus récente.
 */
@Entity(tableName = "sync_outbox", primaryKeys = ["entity", "uid"])
data class OutboxEntry(
    val entity: String,
    val uid: String,
    /** "upsert" ou "delete". */
    val op: String,
    val queuedAt: Long,
    /** Révision serveur connue au moment d'une suppression. */
    @ColumnInfo(defaultValue = "0") val baseRev: Long = 0,
)

// ---- Projections de requêtes ----

data class TransactionDetails(
    @Embedded val transaction: Transaction,
    val categoryName: String?,
    val categoryColor: Long?,
    val categoryKind: String?,
    val subCategoryName: String?,
    val memberName: String?,
    val categoryIcon: String? = null,
    /** L'intitulé est une épargne : l'opération est une allocation à cette épargne. */
    val subIsSavings: Boolean = false,
    /**
     * Dépense saisie sur l'intitulé d'une épargne budgétée ce mois-là : le budget a déjà été alloué
     * (déduit du solde du mois), l'opération est déduite de l'épargne.
     */
    val fromSavingsBudget: Boolean = false,
) {
    /** Libellé principal : l'intitulé s'il existe, sinon la catégorie. */
    val title: String get() = subCategoryName ?: categoryName ?: "Sans catégorie"
}

/** Allocations (montants mis de côté) d'une épargne pour un mois. */
data class SavingsAllocation(val month: String, val fundId: Long, val totalCents: Long)

/** Dépenses d'une épargne budgétée, par mois et par catégorie / intitulé. */
data class SavingsSpending(
    val month: String,
    val fundId: Long,
    val categoryId: Long?,
    val subCategoryId: Long?,
    val totalCents: Long,
)

data class MonthTotals(
    val month: String,
    val incomeCents: Long,
    val expenseCents: Long,
    val preConsumedCents: Long,
)

data class Aggregate(
    val month: String,
    val categoryId: Long?,
    val subCategoryId: Long?,
    val totalCents: Long,
)
