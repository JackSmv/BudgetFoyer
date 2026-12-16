package com.foyer.budget.sync

import com.foyer.budget.i18n.L10n
import com.foyer.budget.R
import androidx.room.withTransaction
import com.foyer.budget.data.AppDatabase
import com.foyer.budget.data.Budget
import com.foyer.budget.data.BudgetSection
import com.foyer.budget.data.CapMode
import com.foyer.budget.data.SectionCap
import com.foyer.budget.data.Category
import com.foyer.budget.data.CategoryKind
import com.foyer.budget.data.Member
import com.foyer.budget.data.OutboxEntry
import com.foyer.budget.data.Project
import com.foyer.budget.data.ProjectEntry
import com.foyer.budget.data.ProjectEntryType
import com.foyer.budget.data.SettingsStore
import com.foyer.budget.data.SubCategory
import com.foyer.budget.data.Transaction
import com.foyer.budget.data.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** Google Sheet tab names (and queue entry names). */
object SyncTables {
    const val CATEGORIES = "categories"
    const val SUBS = "sous_categories"
    const val MEMBERS = "membres"
    const val TRANSACTIONS = "operations"
    const val BUDGETS = "budgets"
    const val SECTION_CAPS = "plafonds_sections"
    const val PROJECTS = "projets"
    const val PROJECT_ENTRIES = "projets_mouvements"

    const val UPSERT = "upsert"
    const val DELETE = "delete"

    fun budgetUid(subUid: String, month: String) = "${subUid}_$month"
}

data class SyncStatus(
    val running: Boolean = false,
    val lastSyncAt: Long = 0,
    val lastError: String? = null,
    /** Last attempt without a connection: nothing serious, the upload will happen when internet is back. */
    val offline: Boolean = false,
    val lastSent: Int = 0,
    val lastReceived: Int = 0,
)

sealed interface SyncResult {
    data class Success(val sent: Int, val received: Int) : SyncResult
    data object NotConfigured : SyncResult
    data class Failure(val message: String) : SyncResult
}

/**
 * "Offline first" sync with the Google Sheet:
 * 1. all pending local changes are sent;
 * 2. the server applies "most recent wins" and returns what changed elsewhere;
 * 3. those changes are applied locally, unless a more recent local change is still pending.
 */
class SyncEngine(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val api: SyncApi = HttpSyncApi(),
) {
    private val mutex = Mutex()
    private val outbox = db.outboxDao()
    private val categoryDao = db.categoryDao()
    private val memberDao = db.memberDao()
    private val transactionDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val capDao = db.sectionCapDao()
    private val projectDao = db.projectDao()

    private val _status = MutableStateFlow(SyncStatus(lastSyncAt = settings.lastSyncAt))
    val status: StateFlow<SyncStatus> = _status.asStateFlow()
    val pendingCount: Flow<Int> = outbox.observeCount()

    /** Is there anything waiting to be sent? */
    suspend fun hasPending(): Boolean = outbox.all().isNotEmpty()

    suspend fun sync(): SyncResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            val config = settings.syncConfig.value
            if (!config.isConfigured) return@withContext SyncResult.NotConfigured
            _status.update { it.copy(running = true) }
            try {
                if (!settings.initialUploadDone) queueEverything()
                val pending = outbox.all()
                val changes = JSONArray()
                pending.forEach { e -> buildChange(e)?.let(changes::put) }

                val request = JSONObject()
                    .put("key", config.secret)
                    .put("deviceId", settings.deviceId)
                    .put("deviceName", settings.deviceName.value)
                    .put("since", if (settings.revisionsKnown) settings.lastRev else 0L)
                    .put("changes", changes)
                val response = api.exchange(config.scriptUrl, request)
                if (!response.optBoolean("ok")) {
                    throw SyncException(serverError(response.optString("error")))
                }

                // Sent successfully: only remove entries that were not modified in the meantime.
                // A script not yet redeployed ignores the tabs it does not know (it returns no rows for them):
                // those changes stay queued until the new script is deployed.
                val rows = response.optJSONObject("rows") ?: JSONObject()
                pending.filter { rows.has(it.entity) }.forEach { outbox.remove(it.entity, it.uid, it.queuedAt) }
                applyAcks(response.optJSONObject("acks"))
                val received = applyRemote(rows)

                settings.lastRev = response.getLong("rev")
                // Only the new script version returns "acks" and revisions.
                if (response.has("acks")) settings.revisionsKnown = true
                settings.initialUploadDone = true
                settings.lastSyncAt = System.currentTimeMillis()
                _status.value = SyncStatus(
                    lastSyncAt = settings.lastSyncAt, lastSent = pending.size, lastReceived = received,
                )
                SyncResult.Success(pending.size, received)
            } catch (e: Exception) {
                val message = (e as? SyncException)?.message ?: (e.message ?: e.javaClass.simpleName)
                val offline = (e as? SyncException)?.offline == true
                _status.update { it.copy(running = false, lastError = message, offline = offline) }
                SyncResult.Failure(message)
            }
        }
    }

    /** First upload to a sheet: all local data is queued. */
    private suspend fun queueEverything() {
        val now = System.currentTimeMillis()
        val entries = buildList {
            categoryDao.allCategories().forEach { add(OutboxEntry(SyncTables.CATEGORIES, it.uid, SyncTables.UPSERT, now)) }
            val subs = categoryDao.allSubs()
            subs.forEach { add(OutboxEntry(SyncTables.SUBS, it.uid, SyncTables.UPSERT, now)) }
            memberDao.all().forEach { add(OutboxEntry(SyncTables.MEMBERS, it.uid, SyncTables.UPSERT, now)) }
            transactionDao.all().forEach { add(OutboxEntry(SyncTables.TRANSACTIONS, it.uid, SyncTables.UPSERT, now)) }
            val subUid = subs.associate { it.id to it.uid }
            budgetDao.all().forEach { b ->
                subUid[b.subCategoryId]?.let {
                    add(OutboxEntry(SyncTables.BUDGETS, SyncTables.budgetUid(it, b.yearMonth), SyncTables.UPSERT, now))
                }
            }
            capDao.all().forEach { add(OutboxEntry(SyncTables.SECTION_CAPS, it.uid, SyncTables.UPSERT, now)) }
            projectDao.allProjects().forEach { add(OutboxEntry(SyncTables.PROJECTS, it.uid, SyncTables.UPSERT, now)) }
            projectDao.allEntries().forEach { add(OutboxEntry(SyncTables.PROJECT_ENTRIES, it.uid, SyncTables.UPSERT, now)) }
        }.filterNot { outbox.isPending(it.entity, it.uid) }
        outbox.upsertAll(entries)
    }

    // ---------- Upload ----------

    private suspend fun buildChange(e: OutboxEntry): JSONObject? {
        val change = JSONObject().put("table", e.entity).put("uid", e.uid)
        if (e.op == SyncTables.DELETE) {
            return change.put("op", SyncTables.DELETE).put("updatedAt", e.queuedAt).put("baseRev", e.baseRev)
        }
        var baseRev = 0L
        val (updatedAt, data) = when (e.entity) {
            SyncTables.CATEGORIES -> categoryDao.categoryByUid(e.uid)?.let { c ->
                c.updatedAt to JSONObject()
                    .put("nom", c.name).put("type", c.kind.name).put("couleur", c.colorArgb).put("ordre", c.position).put("icone", c.icon)
                    .put("epargne", c.isSavings)
            }
            SyncTables.SUBS -> categoryDao.subByUid(e.uid)?.let { s ->
                val cat = categoryDao.categoryById(s.categoryId)
                s.updatedAt to JSONObject()
                    .put("categorie_uid", cat?.uid ?: "").put("categorie", cat?.name ?: "")
                    .put("nom", s.name).put("ordre", s.position).put("epargne", s.isSavings)
            }
            SyncTables.MEMBERS -> memberDao.byUid(e.uid)?.let { m -> m.updatedAt to JSONObject().put("nom", m.name) }
            SyncTables.TRANSACTIONS -> transactionDao.byUid(e.uid)?.let { t ->
                baseRev = t.syncRev
                val cat = t.categoryId?.let { categoryDao.categoryById(it) }
                val sub = t.subCategoryId?.let { categoryDao.subById(it) }
                val member = t.memberId?.let { memberDao.byId(it) }
                val savings = t.savingsSubId?.let { categoryDao.subById(it) }
                t.updatedAt to JSONObject()
                    .put("date", t.date.toString())
                    .put("mois_budgetaire", t.budgetMonth)
                    .put("type", t.type.name)
                    .put("montant", centsToUnits(t.amountCents))
                    .put("categorie_uid", cat?.uid ?: "").put("categorie", cat?.name ?: "")
                    .put("sous_categorie_uid", sub?.uid ?: "").put("sous_categorie", sub?.name ?: "")
                    .put("membre_uid", member?.uid ?: "").put("membre", member?.name ?: "")
                    .put("deja_consomme", t.preConsumed)
                    .put("note", t.note)
                    .put("brouillon", t.draft)
                    .put("epargne_uid", savings?.uid ?: "").put("epargne", savings?.name ?: "")
                    .put("conflit", t.conflictCount)
                    .put("conflit_details", t.conflictDetails ?: "")
            }
            SyncTables.BUDGETS -> {
                val (subUid, month) = splitBudgetUid(e.uid) ?: return null
                val sub = categoryDao.subByUid(subUid) ?: return null
                budgetDao.get(sub.id, month)?.let { b ->
                    baseRev = b.syncRev
                    b.updatedAt to JSONObject()
                        .put("sous_categorie_uid", subUid).put("sous_categorie", sub.name)
                        .put("mois", month).put("plafond", centsToUnits(b.limitCents))
                        .put("description", b.description)
                        .put("prix_unitaire", b.unitPriceCents?.let(::centsToUnits) ?: "")
                        .put("quantite", b.quantity ?: "")
                        .put("echeance", b.dueDate?.toString() ?: "")
                        .put("conflit", b.conflictCount)
                        .put("conflit_details", b.conflictDetails ?: "")
                }
            }
            SyncTables.SECTION_CAPS -> {
                val (section, month) = splitCapUid(e.uid) ?: return null
                capDao.get(month, section)?.let { c ->
                    c.updatedAt to JSONObject()
                        .put("mois", month).put("section", section.name).put("mode", c.mode.name)
                        .put("montant", c.amountCents?.let(::centsToUnits) ?: "")
                        .put("pourcentage", c.percent ?: "")
                }
            }
            SyncTables.PROJECTS -> projectDao.projectByUid(e.uid)?.let { p ->
                p.updatedAt to JSONObject()
                    .put("nom", p.name).put("objectif", centsToUnits(p.targetCents))
                    .put("note", p.note).put("termine", p.closed).put("icone", p.icon)
            }
            SyncTables.PROJECT_ENTRIES -> projectDao.entryByUid(e.uid)?.let { x ->
                val project = projectDao.projectById(x.projectId)
                val fund = x.savingsSubId?.let { categoryDao.subById(it) }
                x.updatedAt to JSONObject()
                    .put("projet_uid", project?.uid ?: "").put("projet", project?.name ?: "")
                    .put("type", x.type.name).put("date", x.date.toString())
                    .put("montant", centsToUnits(x.amountCents)).put("libelle", x.label)
                    .put("epargne_uid", fund?.uid ?: "").put("source", x.sourceName)
            }
            else -> null
        } ?: return null // the row no longer exists: a deletion will follow
        return change.put("op", SyncTables.UPSERT).put("updatedAt", updatedAt).put("baseRev", baseRev).put("data", data)
    }

    // ---------- Download ----------

    /** Applies received rows in dependency order. Returns the number of rows applied. */
    private suspend fun applyRemote(rows: JSONObject): Int = db.withTransaction {
        var count = 0
        rows.forEachRow(SyncTables.CATEGORIES) { if (applyCategory(it)) count++ }
        rows.forEachRow(SyncTables.SUBS) { if (applySub(it)) count++ }
        rows.forEachRow(SyncTables.MEMBERS) { if (applyMember(it)) count++ }
        rows.forEachRow(SyncTables.TRANSACTIONS) { if (applyTransaction(it)) count++ }
        rows.forEachRow(SyncTables.BUDGETS) { if (applyBudget(it)) count++ }
        rows.forEachRow(SyncTables.SECTION_CAPS) { if (applySectionCap(it)) count++ }
        rows.forEachRow(SyncTables.PROJECTS) { if (applyProject(it)) count++ }
        rows.forEachRow(SyncTables.PROJECT_ENTRIES) { if (applyProjectEntry(it)) count++ }
        count
    }

    /** The server reports the revision assigned to each of our changes. */
    private suspend fun applyAcks(acks: JSONObject?) {
        if (acks == null) return
        acks.optJSONObject(SyncTables.TRANSACTIONS)?.let { o ->
            o.keys().forEach { uid -> transactionDao.setSyncRev(uid, o.optLong(uid)) }
        }
        acks.optJSONObject(SyncTables.BUDGETS)?.let { o ->
            o.keys().forEach { uid ->
                val (subUid, month) = splitBudgetUid(uid) ?: return@forEach
                categoryDao.subByUid(subUid)?.let { budgetDao.setSyncRev(it.id, month, o.optLong(uid)) }
            }
        }
    }

    private class Remote(val json: JSONObject) {
        val uid: String = json.optString("uid")
        val deleted: Boolean = json.optBoolean("supprime")
        val updatedAt: Long = json.optLong("maj_ms")
        val device: String = json.optString("appareil")

        /** Sheet boolean (true/false or "TRUE"/"FALSE"); null if the column is missing or empty. */
        fun bool(key: String): Boolean? = when (val v = json.opt(key)) {
            is Boolean -> v
            is String -> when (v.trim().lowercase()) { "true", "vrai", "1" -> true; "false", "faux", "0" -> false; else -> null }
            is Number -> v.toInt() != 0
            else -> null
        }
        val rev: Long = json.optLong("rev")
        val conflictCount: Int = json.optString("conflit").toDoubleOrNull()?.toInt() ?: 0
        fun str(key: String) = json.optString(key).takeIf { it.isNotEmpty() && it != "null" }
    }

    /** Should the local version be overwritten? Not if a local change is pending, or if it is more recent. */
    private suspend fun shouldApply(table: String, r: Remote, localUpdatedAt: Long?): Boolean {
        if (r.uid.isEmpty() || outbox.isPending(table, r.uid)) return false
        return localUpdatedAt == null || r.updatedAt >= localUpdatedAt
    }

    private suspend fun applyCategory(r: Remote): Boolean {
        val local = categoryDao.categoryByUid(r.uid)
        if (!shouldApply(SyncTables.CATEGORIES, r, local?.updatedAt)) return false
        if (r.deleted) return local?.let { categoryDao.delete(it); true } ?: false
        val kind = runCatching { CategoryKind.valueOf(r.str("type") ?: "") }.getOrNull() ?: return false
        val c = Category(
            id = local?.id ?: 0, name = r.str("nom") ?: return false, kind = kind,
            colorArgb = r.json.optLong("couleur", 0xFF8D9AA8), position = r.json.optInt("ordre"),
            uid = r.uid, updatedAt = r.updatedAt, updatedBy = r.device,
            // Old sheet without an "icone" column: keep the local icon.
            icon = r.str("icone")?.takeIf { it.isNotBlank() } ?: local?.icon.orEmpty(),
            // Sheet without an "epargne" column (old script): keep the local value.
            isSavings = r.bool("epargne") ?: local?.isSavings ?: false,
        )
        if (local == null) categoryDao.insert(c) else categoryDao.update(c)
        return true
    }

    private suspend fun applySub(r: Remote): Boolean {
        val local = categoryDao.subByUid(r.uid)
        if (!shouldApply(SyncTables.SUBS, r, local?.updatedAt)) return false
        if (r.deleted) return local?.let { categoryDao.delete(it); true } ?: false
        val cat = r.str("categorie_uid")?.let { categoryDao.categoryByUid(it) } ?: return false
        val s = SubCategory(
            id = local?.id ?: 0, categoryId = cat.id, name = r.str("nom") ?: return false,
            position = r.json.optInt("ordre"), uid = r.uid, updatedAt = r.updatedAt, updatedBy = r.device,
            // Sheet without an "epargne" column (old script): keep the local value.
            isSavings = r.bool("epargne") ?: local?.isSavings ?: false,
        )
        if (local == null) categoryDao.insert(s) else categoryDao.update(s)
        return true
    }

    private suspend fun applyMember(r: Remote): Boolean {
        val local = memberDao.byUid(r.uid)
        if (!shouldApply(SyncTables.MEMBERS, r, local?.updatedAt)) return false
        if (r.deleted) return local?.let { memberDao.delete(it); true } ?: false
        val m = Member(id = local?.id ?: 0, name = r.str("nom") ?: return false, uid = r.uid, updatedAt = r.updatedAt, updatedBy = r.device)
        if (local == null) memberDao.insert(m) else memberDao.update(m)
        return true
    }

    private suspend fun applyTransaction(r: Remote): Boolean {
        val local = transactionDao.byUid(r.uid)
        if (!shouldApply(SyncTables.TRANSACTIONS, r, local?.updatedAt)) return false
        if (r.deleted) return local?.let { transactionDao.deleteById(it.id); true } ?: false
        val date = runCatching { LocalDate.parse(r.str("date")) }.getOrNull() ?: return false
        val type = runCatching { TransactionType.valueOf(r.str("type") ?: "") }.getOrNull() ?: return false
        val t = Transaction(
            id = local?.id ?: 0,
            amountCents = unitsToCents(r.json.opt("montant")) ?: return false,
            type = type,
            categoryId = r.str("categorie_uid")?.let { categoryDao.categoryByUid(it)?.id },
            subCategoryId = r.str("sous_categorie_uid")?.let { categoryDao.subByUid(it)?.id },
            memberId = r.str("membre_uid")?.let { memberDao.byUid(it)?.id },
            date = date,
            budgetMonth = r.str("mois_budgetaire") ?: date.toString().take(7),
            preConsumed = r.json.optBoolean("deja_consomme"),
            note = r.str("note") ?: "",
            draft = r.json.optBoolean("brouillon"),
            // Old sheet without an "epargne_uid" column: keep the local value.
            savingsSubId = if (r.json.has("epargne_uid")) r.str("epargne_uid")?.let { categoryDao.subByUid(it)?.id }
                else local?.savingsSubId,
            syncRev = r.rev,
            conflictCount = r.conflictCount,
            conflictDetails = r.str("conflit_details")?.takeIf { r.conflictCount > 0 },
            uid = r.uid, updatedAt = r.updatedAt, updatedBy = r.device,
        )
        transactionDao.upsert(t)
        return true
    }

    private suspend fun applyBudget(r: Remote): Boolean {
        val (subUid, month) = splitBudgetUid(r.uid) ?: return false
        val sub = categoryDao.subByUid(subUid) ?: return false
        val local = budgetDao.get(sub.id, month)
        if (!shouldApply(SyncTables.BUDGETS, r, local?.updatedAt)) return false
        if (r.deleted) return local?.let { budgetDao.delete(sub.id, month); true } ?: false
        val limit = unitsToCents(r.json.opt("plafond")) ?: return false
        val unitPrice = unitsToCents(r.json.opt("prix_unitaire"))?.takeIf { it > 0 }
        val quantity = r.json.opt("quantite").let { q ->
            when (q) {
                is Number -> q.toDouble()
                is String -> q.replace(',', '.').trim().toDoubleOrNull()
                else -> null
            }
        }?.takeIf { it > 0 }
        budgetDao.upsert(
            Budget(
                sub.id, month, limit, updatedAt = r.updatedAt, updatedBy = r.device,
                description = r.str("description") ?: "",
                syncRev = r.rev,
                conflictCount = r.conflictCount,
                conflictDetails = r.str("conflit_details")?.takeIf { r.conflictCount > 0 },
                // After a conflict merge the limit is no longer unit price × quantity: keep the amount only.
                unitPriceCents = unitPrice.takeIf { quantity != null && r.conflictCount == 0 },
                quantity = quantity.takeIf { unitPrice != null && r.conflictCount == 0 },
                dueDate = r.str("echeance")?.let { runCatching { java.time.LocalDate.parse(it.take(10)) }.getOrNull() },
            )
        )
        return true
    }

    private suspend fun applySectionCap(r: Remote): Boolean {
        val (section, month) = splitCapUid(r.uid) ?: return false
        val local = capDao.get(month, section)
        if (!shouldApply(SyncTables.SECTION_CAPS, r, local?.updatedAt)) return false
        if (r.deleted) return local?.let { capDao.delete(month, section); true } ?: false
        val mode = runCatching { CapMode.valueOf(r.str("mode") ?: "") }.getOrNull() ?: return false
        val percent = r.json.opt("pourcentage").let { p ->
            when (p) {
                is Number -> p.toDouble()
                is String -> p.replace(',', '.').trim().toDoubleOrNull()
                else -> null
            }
        }
        capDao.upsert(
            SectionCap(
                month, section, mode,
                amountCents = unitsToCents(r.json.opt("montant")).takeIf { mode == CapMode.AMOUNT },
                percent = percent.takeIf { mode == CapMode.PERCENT },
                updatedAt = r.updatedAt, updatedBy = r.device,
            )
        )
        return true
    }

    private suspend fun applyProject(r: Remote): Boolean {
        val local = projectDao.projectByUid(r.uid)
        if (!shouldApply(SyncTables.PROJECTS, r, local?.updatedAt)) return false
        if (r.deleted) return local?.let { projectDao.delete(it); true } ?: false
        val p = Project(
            id = local?.id ?: 0, name = r.str("nom") ?: return false,
            targetCents = unitsToCents(r.json.opt("objectif")) ?: 0,
            note = r.str("note") ?: "", closed = r.bool("termine") ?: false,
            // Sheet without an "icone" column (old script): keep the local icon.
            icon = if (r.json.has("icone")) r.str("icone").orEmpty() else local?.icon.orEmpty(),
            uid = r.uid, updatedAt = r.updatedAt, updatedBy = r.device,
        )
        if (local == null) projectDao.insert(p) else projectDao.update(p)
        return true
    }

    private suspend fun applyProjectEntry(r: Remote): Boolean {
        val local = projectDao.entryByUid(r.uid)
        if (!shouldApply(SyncTables.PROJECT_ENTRIES, r, local?.updatedAt)) return false
        if (r.deleted) return local?.let { projectDao.deleteEntry(it.id); true } ?: false
        val project = r.str("projet_uid")?.let { projectDao.projectByUid(it) } ?: return false
        val type = runCatching { ProjectEntryType.valueOf(r.str("type") ?: "") }.getOrNull() ?: return false
        val date = runCatching { LocalDate.parse(r.str("date")?.take(10)) }.getOrNull() ?: return false
        projectDao.upsert(
            ProjectEntry(
                id = local?.id ?: 0, projectId = project.id, type = type,
                amountCents = unitsToCents(r.json.opt("montant")) ?: return false,
                date = date, label = r.str("libelle") ?: "",
                savingsSubId = r.str("epargne_uid")?.let { categoryDao.subByUid(it)?.id }.takeIf { type == ProjectEntryType.FUNDING },
                sourceName = r.str("source") ?: "",
                uid = r.uid, updatedAt = r.updatedAt, updatedBy = r.device,
            )
        )
        return true
    }

    private suspend fun JSONObject.forEachRow(table: String, block: suspend (Remote) -> Unit) {
        val arr = optJSONArray(table) ?: return
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { block(Remote(it)) }
    }

    companion object {
        /** Known script errors (old French or new English wording) shown in the app language. */
        fun serverError(error: String): String = when (error) {
            "", "Unknown server error" -> L10n.string(R.string.sync_unknown_server_error)
            "Clé secrète invalide", "Invalid secret key" -> L10n.string(R.string.sync_bad_key)
            "Requête illisible", "Unreadable request" -> L10n.string(R.string.sync_bad_request)
            else -> error
        }

        fun splitBudgetUid(uid: String): Pair<String, String>? {
            val i = uid.lastIndexOf('_')
            return if (i <= 0 || i == uid.length - 1) null else uid.substring(0, i) to uid.substring(i + 1)
        }

        /** "FIXED_2026-12" -> (FIXED, "2026-12"). */
        fun splitCapUid(uid: String): Pair<BudgetSection, String>? {
            val i = uid.indexOf('_')
            if (i <= 0 || i == uid.length - 1) return null
            val section = runCatching { BudgetSection.valueOf(uid.substring(0, i)) }.getOrNull() ?: return null
            return section to uid.substring(i + 1)
        }

        fun centsToUnits(cents: Long): Double = BigDecimal(cents).movePointLeft(2).toDouble()

        fun unitsToCents(value: Any?): Long? = when (value) {
            null, JSONObject.NULL, "" -> null
            else -> runCatching {
                BigDecimal(value.toString().replace(',', '.')).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
            }.getOrNull()
        }
    }
}
