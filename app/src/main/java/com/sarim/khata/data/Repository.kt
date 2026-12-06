package com.sarim.khata.data

import com.sarim.khata.backup.BackupCodec
import com.sarim.khata.backup.CsvCodec
import com.sarim.khata.backup.CsvParseResult
import com.sarim.khata.backup.ImportMode
import com.sarim.khata.backup.ImportReport
import com.sarim.khata.backup.ParsedBackup
import com.sarim.khata.backup.V2Settings
import com.sarim.khata.backup.toLedgerEntry
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.ItemDraft
import com.sarim.khata.domain.ItemRow
import com.sarim.khata.domain.ItemState
import com.sarim.khata.domain.ItemSummary
import com.sarim.khata.domain.Ledger
import com.sarim.khata.domain.LedgerEntry
import com.sarim.khata.domain.RecurrenceUnit
import com.sarim.khata.domain.Recurring
import com.sarim.khata.domain.Text
import com.sarim.khata.domain.toItemRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

/** What the editor collects before an entry is written. */
data class EntryDraft(
    val personId: String,
    val amount: Long,
    val direction: Direction,
    val category: String = Categories.OTHER,
    val tags: List<String> = emptyList(),
    val note: String = "",
    val date: Long = DateUtil.todayEpochDay(),
    val dueDate: Long? = null,
    val kind: EntryKind = EntryKind.NORMAL,
    val links: List<String> = emptyList(),
    val splitGroupId: String? = null,
    val recurringRuleId: String? = null,
)

/** What the person editor collects. */
data class PersonDraft(
    val name: String,
    val note: String = "",
    val phone: String = "",
    val colorIndex: Int = 0,
    val pinnedNote: String = "",
    val defaultCategory: String? = null,
    val defaultTags: List<String> = emptyList(),
    val defaultDirection: Direction? = null,
    val messageLanguage: String = "en",
    val isPrivate: Boolean = false,
    val contactLookupKey: String? = null,
)

/** A row for the ledger list, already filtered and with its running balance. */
data class LedgerRow(
    val entry: EntryEntity,
    val personName: String,
    val runningBalance: Long,
    val paid: Long,
    val remaining: Long,
    val attachmentCount: Int,
)

/** How much space the app is using. */
data class StorageUsage(
    val databaseBytes: Long,
    val attachmentBytes: Long,
    val attachmentCount: Int,
    val entryCount: Int,
    val personCount: Int,
    val auditRows: Int,
    val backupBytes: Long,
    val backupCount: Int,
)

/**
 * The single place the book is read and written.
 *
 * Every write goes through here, which is what keeps the add-as-you-go rule honest:
 * [addEntry] only ever inserts, and settling a balance is its own method that
 * inserts the opposite entry. Nothing in the app marks an entry "paid".
 */
class Repository(
    private val db: KhataDatabase,
    private val clock: Clock = SystemClock,
) {

    private val people: PersonDao get() = db.personDao()
    private val entries: EntryDao get() = db.entryDao()
    private val items: ItemDao get() = db.itemDao()
    private val attachments: AttachmentDao get() = db.attachmentDao()
    private val categories: CategoryDao get() = db.categoryDao()
    private val reminders: ReminderDao get() = db.reminderDao()
    private val recurring: RecurringRuleDao get() = db.recurringRuleDao()
    private val templates: TemplateDao get() = db.templateDao()
    private val audit: AuditLogDao get() = db.auditLogDao()
    private val presets: FilterPresetDao get() = db.filterPresetDao()
    private val settingsDao: SettingDao get() = db.settingDao()

    val settings = SettingsStore(settingsDao)

    // ---- Reading ----------------------------------------------------------

    fun observePeopleWithBalances(): Flow<List<PersonWithBalance>> =
        entries.observePeopleWithBalances(clock.todayEpochDay())

    fun observePeople(): Flow<List<PersonEntity>> = people.observeActive()

    fun observePerson(id: String): Flow<PersonEntity?> = people.observeById(id)

    fun observeEntries(personId: String): Flow<List<EntryEntity>> = entries.observeForPerson(personId)

    fun observeAllEntries(): Flow<List<EntryEntity>> = entries.observeAll()

    fun observeDeletedEntries(): Flow<List<EntryEntity>> = entries.observeDeleted()

    fun observeDeletedPeople(): Flow<List<PersonEntity>> = people.observeDeleted()

    fun observeArchivedPeople(): Flow<List<PersonEntity>> = people.observeArchived()

    fun observeCategories(): Flow<List<CategoryEntity>> = categories.observeAll()

    fun observeReminders(): Flow<List<ReminderEntity>> = reminders.observeAll()

    fun observeRecurring(): Flow<List<RecurringRuleEntity>> = recurring.observeAll()

    fun observeTemplates(): Flow<List<TemplateEntity>> = templates.observeAll()

    fun observePresets(): Flow<List<FilterPresetEntity>> = presets.observeAll()

    fun observeAudit(limit: Int = 500): Flow<List<AuditLogEntity>> = audit.observeRecent(limit)

    fun observeAttachments(entryId: String): Flow<List<AttachmentEntity>> =
        attachments.observeForEntry(entryId)

    suspend fun person(id: String): PersonEntity? = people.byId(id)

    suspend fun entry(id: String): EntryEntity? = entries.byId(id)

    suspend fun allPeople(): List<PersonEntity> = people.allActive()

    suspend fun allEntries(): List<EntryEntity> = entries.all()

    suspend fun entriesFor(personId: String): List<EntryEntity> = entries.forPerson(personId)

    suspend fun personName(id: String): String = people.byId(id)?.name.orEmpty()

    suspend fun ledgerEntriesFor(personId: String): List<LedgerEntry> =
        entries.forPerson(personId).map { it.toLedgerEntry() }

    suspend fun balanceOf(personId: String): Long = Ledger.balance(ledgerEntriesFor(personId))

    suspend fun summaryOf(personId: String): com.sarim.khata.domain.LedgerSummary =
        Ledger.summarize(ledgerEntriesFor(personId), clock.todayEpochDay())

    suspend fun allTags(): List<String> =
        entries.distinctTagBlobs().flatMap { Json.decodeList(it) }.distinct().sorted()

    /** The amounts most recently used, biggest first, for the quick chips. */
    suspend fun recentAmounts(limit: Int = 6): List<Long> =
        entries.all()
            .sortedByDescending { it.createdAt }
            .map { it.amount }
            .filter { it > 0L }
            .distinct()
            .take(limit)

    suspend fun allCategories(): List<CategoryEntity> = categories.all()

    suspend fun customCategoryNames(): Map<String, String> =
        categories.all().associate { it.key to it.displayName }

    suspend fun attachmentIds(): Set<String> = attachments.entryIdsWithAttachments().toSet()

    suspend fun attachmentsFor(entryId: String): List<AttachmentEntity> = attachments.forEntry(entryId)

    // ---- People -----------------------------------------------------------

    suspend fun addPerson(draft: PersonDraft): String {
        val now = clock.nowMillis()
        val name = Text.normalizeName(draft.name)
        require(name.isNotBlank()) { "A person needs a name." }
        val id = UUID.randomUUID().toString()
        val person = PersonEntity(
            id = id,
            name = name,
            note = draft.note.trim(),
            phone = draft.phone.trim(),
            colorIndex = draft.colorIndex,
            createdAt = now,
            updatedAt = now,
            pinnedNote = draft.pinnedNote.trim(),
            defaultCategory = draft.defaultCategory,
            defaultTags = Json.encodeList(draft.defaultTags),
            defaultDirection = draft.defaultDirection?.storage,
            messageLanguage = draft.messageLanguage,
            isPrivate = draft.isPrivate,
            contactLookupKey = draft.contactLookupKey,
        )
        people.insert(person)
        log("PERSON_ADDED", "PERSON", id, "Added ${person.name}")
        return id
    }

    suspend fun updatePerson(id: String, draft: PersonDraft) {
        val existing = people.byId(id) ?: return
        val name = Text.normalizeName(draft.name)
        require(name.isNotBlank()) { "A person needs a name." }
        val updated = existing.copy(
            name = name,
            note = draft.note.trim(),
            phone = draft.phone.trim(),
            colorIndex = draft.colorIndex,
            updatedAt = clock.nowMillis(),
            pinnedNote = draft.pinnedNote.trim(),
            defaultCategory = draft.defaultCategory,
            defaultTags = Json.encodeList(draft.defaultTags),
            defaultDirection = draft.defaultDirection?.storage,
            messageLanguage = draft.messageLanguage,
            isPrivate = draft.isPrivate,
            contactLookupKey = draft.contactLookupKey,
        )
        people.update(updated)
        log("PERSON_UPDATED", "PERSON", id, "Updated ${updated.name}", existing.name, updated.name)
    }

    suspend fun setPinnedNote(id: String, note: String) {
        people.setPinnedNote(id, note.trim(), clock.nowMillis())
        log("PERSON_NOTE", "PERSON", id, "Pinned note updated")
    }

    suspend fun setArchived(id: String, archived: Boolean) {
        people.setArchived(id, archived)
        log(if (archived) "PERSON_ARCHIVED" else "PERSON_UNARCHIVED", "PERSON", id, "Archived=$archived")
    }

    suspend fun setFavorite(id: String, favorite: Boolean) {
        people.setFavorite(id, favorite)
    }

    suspend fun setPrivate(id: String, isPrivate: Boolean) {
        people.setPrivate(id, isPrivate)
    }

    suspend fun setMessageLanguage(id: String, language: String) {
        people.setMessageLanguage(id, language)
    }

    suspend fun setDefaults(id: String, category: String?, tags: List<String>, direction: Direction?) {
        people.setDefaults(id, category, Json.encodeList(tags), direction?.storage)
    }

    suspend fun deletePerson(id: String) {
        val person = people.byId(id) ?: return
        val at = clock.nowMillis()
        people.softDelete(id, at)
        entries.forPerson(id).forEach { entries.softDelete(it.id, at) }
        reminders.deleteForPerson(id)
        log("PERSON_DELETED", "PERSON", id, "Deleted ${person.name} (recoverable)")
    }

    suspend fun restorePerson(id: String) {
        people.restore(id)
        entries.forPersonIncludingDeleted(id).forEach { entries.restore(it.id) }
        log("PERSON_RESTORED", "PERSON", id, "Restored")
    }

    /** Moves every entry from [fromId] to [intoId], then deletes [fromId]. */
    suspend fun mergePeople(fromId: String, intoId: String): Int {
        if (fromId == intoId) return 0
        val from = people.byId(fromId) ?: return 0
        val into = people.byId(intoId) ?: return 0
        val moved = entries.forPerson(fromId)
        val now = clock.nowMillis()
        entries.bulkMove(moved.map { it.id }, intoId, now)
        people.softDelete(fromId, now)
        reminders.deleteForPerson(fromId)
        log("PERSON_MERGED", "PERSON", fromId, "Merged ${from.name} into ${into.name}; ${moved.size} entries moved")
        return moved.size
    }

    // ---- Entries ----------------------------------------------------------

    /**
     * Adds one movement of money. This only ever inserts: a repayment is a new
     * entry in the opposite direction, never an edit of the original.
     */
    suspend fun addEntry(draft: EntryDraft): String {
        require(draft.personId.isNotBlank()) { "An entry needs a person." }
        require(draft.amount >= 0L) { "An amount cannot be negative." }
        require(draft.amount <= com.sarim.khata.domain.Money.MAX_MINOR) { "That amount is too large." }
        if (draft.kind != EntryKind.NOTE) {
            require(draft.amount > 0L) { "An amount must be more than zero." }
        }
        val now = clock.nowMillis()
        val id = UUID.randomUUID().toString()
        val entity = EntryEntity(
            id = id,
            personId = draft.personId,
            amount = draft.amount,
            direction = draft.direction.storage,
            kind = draft.kind.storage,
            category = draft.category.ifBlank { Categories.OTHER },
            tags = Json.encodeList(draft.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()),
            note = draft.note.trim(),
            date = draft.date,
            dueDate = draft.dueDate,
            createdAt = now,
            updatedAt = now,
            links = Json.encodeList(draft.links),
            splitGroupId = draft.splitGroupId,
            recurringRuleId = draft.recurringRuleId,
            fingerprint = BackupCodec.fingerprint(
                draft.personId, draft.amount, draft.direction, draft.date,
                draft.category.ifBlank { Categories.OTHER }, draft.tags, draft.note.trim(),
            ),
        )
        entries.insert(entity)
        log(
            "ENTRY_ADDED", "ENTRY", id,
            "${entity.direction} ${com.sarim.khata.domain.Money.toPlain(entity.amount)} on ${DateUtil.iso(entity.date)}",
        )
        return id
    }

    /** Corrections only. This is not how a repayment is recorded. */
    suspend fun updateEntry(id: String, draft: EntryDraft) {
        val existing = entries.byId(id) ?: return
        val now = clock.nowMillis()
        val updated = existing.copy(
            personId = draft.personId,
            amount = draft.amount,
            direction = draft.direction.storage,
            kind = draft.kind.storage,
            category = draft.category.ifBlank { Categories.OTHER },
            tags = Json.encodeList(draft.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()),
            note = draft.note.trim(),
            date = draft.date,
            dueDate = draft.dueDate,
            updatedAt = now,
            links = Json.encodeList(draft.links),
            fingerprint = BackupCodec.fingerprint(
                draft.personId, draft.amount, draft.direction, draft.date,
                draft.category.ifBlank { Categories.OTHER }, draft.tags, draft.note.trim(),
            ),
        )
        entries.update(updated)
        log(
            "ENTRY_UPDATED", "ENTRY", id,
            "${updated.direction} ${com.sarim.khata.domain.Money.toPlain(updated.amount)}",
            "${existing.direction} ${com.sarim.khata.domain.Money.toPlain(existing.amount)}",
            "${updated.direction} ${com.sarim.khata.domain.Money.toPlain(updated.amount)}",
        )
    }

    suspend fun flipDirection(id: String) {
        val existing = entries.byId(id) ?: return
        val flipped = Direction.fromStorage(existing.direction).opposite
        entries.update(
            existing.copy(
                direction = flipped.storage,
                updatedAt = clock.nowMillis(),
                fingerprint = BackupCodec.fingerprint(
                    existing.personId, existing.amount, flipped, existing.date, existing.category,
                    Json.decodeList(existing.tags), existing.note,
                ),
            )
        )
        log("ENTRY_FLIPPED", "ENTRY", id, "${existing.direction} → ${flipped.storage}")
    }

    suspend fun duplicateEntry(id: String, date: Long = clock.todayEpochDay()): String? {
        val existing = entries.byId(id) ?: return null
        return addEntry(
            EntryDraft(
                personId = existing.personId,
                amount = existing.amount,
                direction = Direction.fromStorage(existing.direction),
                category = existing.category,
                tags = Json.decodeList(existing.tags),
                note = existing.note,
                date = date,
                dueDate = null,
                kind = EntryKind.fromStorage(existing.kind),
            )
        )
    }

    suspend fun deleteEntry(id: String) {
        val existing = entries.byId(id) ?: return
        entries.softDelete(id, clock.nowMillis())
        reminders.deleteForEntry(id)
        log(
            "ENTRY_DELETED", "ENTRY", id,
            "${existing.direction} ${com.sarim.khata.domain.Money.toPlain(existing.amount)}",
        )
    }

    suspend fun restoreEntry(id: String) {
        entries.restore(id)
        log("ENTRY_RESTORED", "ENTRY", id, "Restored")
    }

    suspend fun deleteEntries(ids: List<String>) {
        if (ids.isEmpty()) return
        val at = clock.nowMillis()
        entries.softDeleteAll(ids, at)
        ids.forEach { reminders.deleteForEntry(it) }
        log("ENTRIES_DELETED", "ENTRY", ids.joinToString(","), "${ids.size} entries deleted")
    }

    suspend fun restoreEntries(ids: List<String>) {
        if (ids.isEmpty()) return
        entries.restoreAll(ids)
        log("ENTRIES_RESTORED", "ENTRY", ids.joinToString(","), "${ids.size} entries restored")
    }

    suspend fun emptyEntryTrash() {
        entries.emptyTrash()
        log("TRASH_EMPTIED", "ENTRY", "", "Entry trash emptied")
    }

    suspend fun emptyPeopleTrash() {
        people.emptyTrash()
        log("TRASH_EMPTIED", "PERSON", "", "People trash emptied")
    }

    suspend fun permanentlyDeleteEntry(id: String) {
        val existing = entries.byId(id) ?: return
        attachments.deleteForEntry(id)
        entries.hardDelete(existing)
        log("ENTRY_PURGED", "ENTRY", id, "Permanently deleted")
    }

    suspend fun permanentlyDeletePerson(id: String) {
        val existing = people.byId(id) ?: return
        people.hardDelete(existing)
        log("PERSON_PURGED", "PERSON", id, "Permanently deleted")
    }

    // ---- Settling ---------------------------------------------------------

    /**
     * Settles a person's balance in full by posting the opposite entry.
     * They owe me 300 → a TOOK entry of 300. I owe them 300 → a GAVE entry of 300.
     */
    suspend fun settleInFull(personId: String, note: String? = null): String? {
        val ledger = ledgerEntriesFor(personId)
        val balance = Ledger.balance(ledger)
        val draft = Ledger.fullSettlement(
            personId = personId,
            balance = balance,
            date = clock.todayEpochDay(),
            openEntryIds = Ledger.openEntries(
                ledger,
                if (balance > 0L) Direction.GAVE else Direction.TOOK,
            ).map { it.id },
            note = note,
        ) ?: return null
        return addEntry(
            EntryDraft(
                personId = personId,
                amount = draft.amount,
                direction = draft.direction,
                category = Categories.OTHER,
                note = draft.note,
                date = draft.date,
                kind = EntryKind.SETTLEMENT,
                links = draft.links,
            )
        )
    }

    /** Pays back one specific entry with an opposite-direction entry. */
    suspend fun repayEntry(entryId: String, amount: Long? = null, note: String = "Settled"): String? {
        val existing = entries.byId(entryId) ?: return null
        val ledgerEntry = existing.toLedgerEntry()
        val draft = Ledger.repayEntry(
            entry = ledgerEntry,
            amount = amount ?: existing.amount,
            date = clock.todayEpochDay(),
            note = note,
        )
        return addEntry(
            EntryDraft(
                personId = draft.personId,
                amount = draft.amount,
                direction = draft.direction,
                category = existing.category,
                tags = Json.decodeList(existing.tags),
                note = draft.note,
                date = draft.date,
                kind = EntryKind.SETTLEMENT,
                links = draft.links,
            )
        )
    }

    /** Settles an arbitrary amount against the oldest open entries. */
    suspend fun settleAmount(personId: String, amount: Long, note: String = "Settled"): String? {
        if (amount <= 0L) return null
        val ledger = ledgerEntriesFor(personId)
        val balance = Ledger.balance(ledger)
        if (balance == 0L) return null
        val direction = if (balance > 0L) Direction.TOOK else Direction.GAVE
        val capped = amount.coerceAtMost(kotlin.math.abs(balance))
        val open = Ledger.openEntries(ledger, direction.opposite)
        var left = capped
        val links = mutableListOf<String>()
        for (entry in open) {
            if (left <= 0L) break
            links += entry.id
            left -= entry.amount
        }
        return addEntry(
            EntryDraft(
                personId = personId,
                amount = capped,
                direction = direction,
                category = Categories.OTHER,
                note = note,
                date = clock.todayEpochDay(),
                kind = EntryKind.SETTLEMENT,
                links = links,
            )
        )
    }

    /** A quick "they paid me back" / "I paid them back" on an entry. */
    /**
     * A quick "I gave" / "I took" on a person's page.
     *
     * The direction the caller passes always wins. A per-person default direction is
     * only a UI preselection for the quick-add bar, never an override here.
     */
    suspend fun addQuickEntry(personId: String, amount: Long, direction: Direction, note: String = ""): String? {
        if (amount <= 0L) return null
        val person = people.byId(personId) ?: return null
        return addEntry(
            EntryDraft(
                personId = personId,
                amount = amount,
                direction = direction,
                category = person.defaultCategory ?: Categories.OTHER,
                tags = Json.decodeList(person.defaultTags),
                note = note,
                date = clock.todayEpochDay(),
            )
        )
    }

    // ---- Bulk -------------------------------------------------------------

    suspend fun bulkSetCategory(ids: List<String>, category: String) {
        if (ids.isEmpty()) return
        entries.bulkSetCategory(ids, category, clock.nowMillis())
        log("BULK_CATEGORY", "ENTRY", ids.joinToString(","), "${ids.size} entries → $category")
    }

    suspend fun bulkSetDate(ids: List<String>, date: Long) {
        if (ids.isEmpty()) return
        entries.bulkSetDate(ids, date, clock.nowMillis())
        log("BULK_DATE", "ENTRY", ids.joinToString(","), "${ids.size} entries → ${DateUtil.iso(date)}")
    }

    suspend fun bulkMove(ids: List<String>, personId: String) {
        if (ids.isEmpty()) return
        entries.bulkMove(ids, personId, clock.nowMillis())
        log("BULK_MOVE", "ENTRY", ids.joinToString(","), "${ids.size} entries moved")
    }

    suspend fun bulkAddTag(ids: List<String>, tag: String) {
        val clean = tag.trim()
        if (ids.isEmpty() || clean.isEmpty()) return
        val now = clock.nowMillis()
        entries.byIds(ids).forEach { entry ->
            val tags = (Json.decodeList(entry.tags) + clean).distinct()
            entries.update(
                entry.copy(tags = Json.encodeList(tags), updatedAt = now)
            )
        }
        log("BULK_TAG", "ENTRY", ids.joinToString(","), "Added \"$clean\" to ${ids.size} entries")
    }

    // ---- Stuff (things lent and borrowed) ---------------------------------

    fun observeItems(): Flow<List<ItemRow>> =
        combine(items.observeAll(), people.observeAll()) { rows, allPeople ->
            val names = allPeople.associate { it.id to it.name }
            rows.map { it.toItemRow(names[it.personId].orEmpty()) }
        }

    fun observeItemsFor(personId: String): Flow<List<ItemRow>> =
        combine(items.observeForPerson(personId), people.observeAll()) { rows, allPeople ->
            val names = allPeople.associate { it.id to it.name }
            rows.map { it.toItemRow(names[it.personId].orEmpty()) }
        }

    suspend fun allItems(): List<ItemRow> {
        val names = people.allActive().associate { it.id to it.name }
        return items.all().map { it.toItemRow(names[it.personId].orEmpty()) }
    }

    suspend fun itemsFor(personId: String): List<ItemRow> {
        val name = people.byId(personId)?.name.orEmpty()
        return items.forPerson(personId).map { it.toItemRow(name) }
    }

    suspend fun itemSummary(now: Long = clock.todayEpochDay()): ItemSummary {
        val all = items.all()
        val outstanding = all.filter { it.returnedAt == null }
        return ItemSummary(
            lentOut = outstanding.count { it.state == ItemState.LENT.storage },
            borrowedIn = outstanding.count { it.state == ItemState.BORROWED.storage },
            returned = all.count { it.returnedAt != null },
            overdue = outstanding.count { DateUtil.isOverdue(it.dueDate, now) },
        )
    }

    suspend fun addItem(draft: ItemDraft): String {
        require(draft.personId.isNotBlank()) { "A thing needs a person." }
        val name = draft.name.trim()
        require(name.isNotBlank()) { "A thing needs a name." }
        val now = clock.nowMillis()
        val id = UUID.randomUUID().toString()
        items.insert(
            ItemEntity(
                id = id,
                personId = draft.personId,
                name = name,
                description = draft.description.trim(),
                state = draft.state.storage,
                condition = draft.condition.trim(),
                estimatedValue = draft.estimatedValue.coerceAtLeast(0L),
                quantity = draft.quantity.coerceAtLeast(1),
                lentDate = draft.lentDate,
                dueDate = draft.dueDate,
                returnedAt = null,
                note = draft.note.trim(),
                tags = Json.encodeList(draft.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()),
                createdAt = now,
                updatedAt = now,
            )
        )
        log("ITEM_ADDED", "ITEM", id, "${draft.state.storage} $name")
        return id
    }

    suspend fun updateItem(id: String, draft: ItemDraft) {
        val existing = items.byId(id) ?: return
        val name = draft.name.trim()
        require(name.isNotBlank()) { "A thing needs a name." }
        items.update(
            existing.copy(
                personId = draft.personId,
                name = name,
                description = draft.description.trim(),
                state = draft.state.storage,
                condition = draft.condition.trim(),
                estimatedValue = draft.estimatedValue.coerceAtLeast(0L),
                quantity = draft.quantity.coerceAtLeast(1),
                lentDate = draft.lentDate,
                dueDate = draft.dueDate,
                note = draft.note.trim(),
                tags = Json.encodeList(draft.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()),
                updatedAt = clock.nowMillis(),
            )
        )
        log("ITEM_UPDATED", "ITEM", id, name)
    }

    suspend fun markItemReturned(id: String) {
        items.markReturned(id, clock.nowMillis())
        log("ITEM_RETURNED", "ITEM", id, "Returned")
    }

    suspend fun markItemNotReturned(id: String) {
        items.markNotReturned(id, clock.nowMillis())
        log("ITEM_UNRETURNED", "ITEM", id, "Marked as out again")
    }

    suspend fun deleteItem(id: String) {
        items.softDelete(id, clock.nowMillis())
        log("ITEM_DELETED", "ITEM", id, "Deleted (recoverable)")
    }

    suspend fun restoreItem(id: String) {
        items.restore(id)
        log("ITEM_RESTORED", "ITEM", id, "Restored")
    }

    suspend fun itemTags(): List<String> =
        items.distinctTagBlobs().flatMap { Json.decodeList(it) }.distinct().sorted()

    // ---- Trash ------------------------------------------------------------

    fun observeTrashedEntries(): Flow<List<EntryEntity>> = entries.observeTrashed()
    fun observeTrashedPeople(): Flow<List<PersonEntity>> = people.observeTrashed()

    suspend fun purgeEntry(id: String) {
        entries.byId(id)?.let { entries.hardDelete(it) }
        log("ENTRY_PURGED", "ENTRY", id, "Deleted forever")
    }

    suspend fun purgePerson(id: String) {
        people.byId(id)?.let { people.hardDelete(it) }
        log("PERSON_PURGED", "PERSON", id, "Deleted forever")
    }

    // ---- Templates, recurring, splits -------------------------------------

    suspend fun skipRecurring(id: String) {
        val rule = recurring.byId(id) ?: return
        val unit = runCatching { RecurrenceUnit.valueOf(rule.unit) }.getOrNull() ?: return
        val next = Recurring.nextDate(rule.nextDate, unit, rule.interval, rule.endDate) ?: return
        recurring.upsert(rule.copy(nextDate = next, skipCount = rule.skipCount + 1))
        log("RECURRING_SKIPPED", "RECURRING", id, "Skipped to $next")
    }

    /**
     * Posts one entry per person from a split.
     *
     * When someone else paid, each of the others gets an entry in the direction
     * opposite to the payer, which is what makes the shares work out.
     */
    suspend fun postSplit(
        total: Long,
        method: com.sarim.khata.domain.SplitMethod,
        participants: List<com.sarim.khata.domain.SplitParticipant>,
        payerId: String?,
    ): Int {
        require(total > 0L) { "A split needs a total." }
        val result = com.sarim.khata.domain.Split.compute(total, method, participants, payerId)
        require(result.isBalanced) { "The shares do not add up to the total." }
        require(result.shares.isNotEmpty()) { "Nobody is in the split." }

        val now = clock.nowMillis()
        val today = clock.todayEpochDay()
        val groupId = UUID.randomUUID().toString()
        val rows = result.shares.map { share ->
            // If I paid, everyone else owes me. If they paid, I owe them.
            val direction = if (payerId == null) Direction.GAVE else Direction.TOOK
            EntryEntity(
                id = UUID.randomUUID().toString(),
                personId = share.personId,
                amount = share.amount,
                direction = direction.storage,
                kind = EntryKind.SPLIT.storage,
                category = Categories.OTHER,
                tags = Json.encodeList(listOf("split")),
                note = "Split of ${com.sarim.khata.domain.Money.toPlain(total)}",
                date = today,
                dueDate = null,
                createdAt = now,
                updatedAt = now,
                links = Json.encodeList(listOf(groupId)),
                splitGroupId = groupId,
            )
        }
        entries.insertAll(rows)
        log("SPLIT_POSTED", "ENTRY", groupId, "Split into ${rows.size} entries")
        return rows.size
    }

    // ---- Categories -------------------------------------------------------

    suspend fun addCategory(displayName: String, icon: String = "category"): String {
        val name = displayName.trim()
        require(name.isNotBlank()) { "A category needs a name." }
        val key = name.uppercase().replace(Regex("[^A-Z0-9]+"), "_").trim('_').ifEmpty { "CUSTOM" }
        val id = key.lowercase()
        categories.upsert(
            CategoryEntity(
                id = id,
                key = key,
                displayName = name,
                icon = icon,
                hueDegrees = Categories.hueFor(key),
                sortOrder = 100 + categories.all().size,
                createdAt = clock.nowMillis(),
            )
        )
        log("CATEGORY_ADDED", "CATEGORY", id, "Added $name")
        return key
    }

    suspend fun renameCategory(key: String, displayName: String) {
        val existing = categories.byKey(key) ?: return
        categories.upsert(existing.copy(displayName = displayName.trim()))
        log("CATEGORY_RENAMED", "CATEGORY", existing.id, "$key → ${displayName.trim()}")
    }

    suspend fun deleteCategory(key: String) {
        categories.deleteByKey(key)
        log("CATEGORY_DELETED", "CATEGORY", key, "Deleted")
    }

    // ---- Templates --------------------------------------------------------

    suspend fun saveTemplate(
        name: String,
        personId: String?,
        amount: Long?,
        direction: Direction,
        category: String,
        tags: List<String>,
        note: String,
    ): String {
        val id = UUID.randomUUID().toString()
        templates.upsert(
            TemplateEntity(
                id = id,
                name = name.trim().ifBlank { "Template" },
                personId = personId,
                amount = amount,
                direction = direction.storage,
                category = category,
                tags = Json.encodeList(tags),
                note = note,
                createdAt = clock.nowMillis(),
            )
        )
        log("TEMPLATE_SAVED", "TEMPLATE", id, name)
        return id
    }

    suspend fun deleteTemplate(id: String) {
        templates.deleteById(id)
        log("TEMPLATE_DELETED", "TEMPLATE", id, "Deleted")
    }

    suspend fun recordTemplateUse(id: String) = templates.recordUse(id)

    // ---- Recurring --------------------------------------------------------

    suspend fun addRecurringRule(
        personId: String,
        amount: Long,
        direction: Direction,
        category: String,
        tags: List<String>,
        note: String,
        unit: RecurrenceUnit,
        interval: Int,
        nextDate: Long,
        endDate: Long? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        recurring.upsert(
            RecurringRuleEntity(
                id = id,
                personId = personId,
                amount = amount,
                direction = direction.storage,
                category = category,
                tags = Json.encodeList(tags),
                note = note,
                unit = unit.name,
                interval = interval.coerceAtLeast(1),
                nextDate = nextDate,
                endDate = endDate,
                active = true,
                createdAt = clock.nowMillis(),
            )
        )
        log("RECURRING_ADDED", "RECURRING", id, "Every ${interval.coerceAtLeast(1)} ${unit.name.lowercase()}")
        return id
    }

    suspend fun setRecurringActive(id: String, active: Boolean) {
        recurring.setActive(id, active)
        log("RECURRING_TOGGLED", "RECURRING", id, "Active=$active")
    }

    suspend fun skipNextOccurrence(id: String) {
        val rule = recurring.byId(id) ?: return
        val next = com.sarim.khata.domain.Recurring.nextDate(
            rule.nextDate, RecurrenceUnit.valueOf(rule.unit), rule.interval, rule.endDate,
        ) ?: return
        recurring.advance(id, next, rule.lastGenerated ?: rule.nextDate)
        log("RECURRING_SKIPPED", "RECURRING", id, "Next → ${DateUtil.iso(next)}")
    }

    suspend fun deleteRecurringRule(id: String) {
        recurring.deleteById(id)
        log("RECURRING_DELETED", "RECURRING", id, "Deleted")
    }

    /** Posts every occurrence that is due, oldest first, and advances the rule. */
    suspend fun runDueRecurring(today: Long = clock.todayEpochDay()): Int {
        var posted = 0
        for (rule in recurring.due(today)) {
            val unit = runCatching { RecurrenceUnit.valueOf(rule.unit) }.getOrNull() ?: continue
            val due = com.sarim.khata.domain.Recurring.dueOccurrences(
                com.sarim.khata.domain.RecurrenceRule(
                    id = rule.id,
                    personId = rule.personId,
                    amount = rule.amount,
                    direction = Direction.fromStorage(rule.direction),
                    category = rule.category,
                    tags = Json.decodeList(rule.tags),
                    note = rule.note,
                    unit = unit,
                    interval = rule.interval,
                    nextDate = rule.nextDate,
                    endDate = rule.endDate,
                    active = rule.active,
                    lastGenerated = rule.lastGenerated,
                ),
                today,
            )
            for (date in due) {
                addEntry(
                    EntryDraft(
                        personId = rule.personId,
                        amount = rule.amount,
                        direction = Direction.fromStorage(rule.direction),
                        category = rule.category,
                        tags = Json.decodeList(rule.tags),
                        note = rule.note,
                        date = date,
                        kind = EntryKind.RECURRING,
                        recurringRuleId = rule.id,
                    )
                )
                posted++
            }
            val next = com.sarim.khata.domain.Recurring.nextDate(
                due.lastOrNull() ?: rule.nextDate, unit, rule.interval, rule.endDate,
            )
            if (next != null) {
                recurring.advance(rule.id, next, due.lastOrNull() ?: rule.nextDate)
            } else {
                recurring.setActive(rule.id, false)
            }
        }
        return posted
    }

    // ---- Reminders --------------------------------------------------------

    suspend fun addReminder(
        title: String,
        fireAt: Long,
        type: String = "ENTRY",
        entryId: String? = null,
        personId: String? = null,
        timeOfDay: Int? = null,
        repeatDays: Int = 0,
    ): String {
        val id = UUID.randomUUID().toString()
        reminders.upsert(
            ReminderEntity(
                id = id,
                title = title.trim(),
                entryId = entryId,
                personId = personId,
                type = type,
                fireAt = fireAt,
                timeOfDay = timeOfDay,
                repeatDays = repeatDays,
                status = "PENDING",
                createdAt = clock.nowMillis(),
            )
        )
        log("REMINDER_ADDED", "REMINDER", id, title)
        return id
    }

    suspend fun snoozeReminder(id: String, until: Long) {
        reminders.snooze(id, until)
        log("REMINDER_SNOOZED", "REMINDER", id, "Until ${DateUtil.iso(until / 86_400_000L)}")
    }

    suspend fun completeReminder(id: String) {
        reminders.setStatus(id, "DONE", clock.nowMillis())
        log("REMINDER_DONE", "REMINDER", id, "Done")
    }

    suspend fun deleteReminder(id: String) {
        reminders.deleteById(id)
        log("REMINDER_DELETED", "REMINDER", id, "Deleted")
    }

    suspend fun dueReminders(now: Long = clock.nowMillis()): List<ReminderEntity> = reminders.due(now)

    suspend fun activeReminders(): List<ReminderEntity> = reminders.active()

    suspend fun markReminderFired(id: String) {
        reminders.setStatus(id, "FIRED", clock.nowMillis())
    }

    suspend fun upsertReminder(reminder: ReminderEntity) = reminders.upsert(reminder)

    // ---- Presets ----------------------------------------------------------

    suspend fun savePreset(name: String, filterJson: String): String {
        val id = UUID.randomUUID().toString()
        presets.upsert(FilterPresetEntity(id, name.trim().ifBlank { "Preset" }, filterJson, clock.nowMillis()))
        return id
    }

    suspend fun deletePreset(id: String) = presets.deleteById(id)

    // ---- Attachments ------------------------------------------------------

    suspend fun addAttachment(
        entryId: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        caption: String = "",
    ): String {
        val id = UUID.randomUUID().toString()
        attachments.insert(
            AttachmentEntity(
                id = id,
                entryId = entryId,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                createdAt = clock.nowMillis(),
                caption = caption,
            )
        )
        log("ATTACHMENT_ADDED", "ATTACHMENT", id, "$fileName on entry $entryId")
        return id
    }

    suspend fun deleteAttachment(id: String) {
        attachments.deleteById(id)
        log("ATTACHMENT_DELETED", "ATTACHMENT", id, "Deleted")
    }

    // ---- Import -----------------------------------------------------------

    /** Applies a parsed backup. Merge keeps what is there; replace wipes first. */
    suspend fun importBackup(parsed: ParsedBackup, mode: ImportMode): ImportReport {
        if (!parsed.isValid) {
            return ImportReport(
                mode, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                parsed.warnings, parsed.errors,
            )
        }
        val warnings = parsed.warnings.toMutableList()
        val errors = mutableListOf<String>()
        var peopleAdded = 0
        var peopleUpdated = 0
        var entriesAdded = 0
        var entriesSkipped = 0

        if (mode == ImportMode.REPLACE) wipe()

        val existingPersonIds = people.allIncludingDeleted().map { it.id }.toSet()
        val existingEntryIds = entries.allIncludingDeleted().map { it.id }.toSet()
        val existingFingerprints = entries.allFingerprints().toSet()

        val peopleToInsert = mutableListOf<PersonEntity>()
        for (person in parsed.people) {
            val existing = people.byId(person.id)
            if (existing == null) {
                peopleToInsert += person
                peopleAdded++
            } else if (mode == ImportMode.REPLACE) {
                people.update(person)
                peopleUpdated++
            } else {
                // Merge: keep the user's edits, only fill in fields that are empty here.
                val merged = existing.copy(
                    note = existing.note.ifBlank { person.note },
                    phone = existing.phone.ifBlank { person.phone },
                )
                if (merged != existing) {
                    people.update(merged)
                    peopleUpdated++
                }
                entriesSkipped += 0
            }
        }
        if (peopleToInsert.isNotEmpty()) people.insertAll(peopleToInsert)

        val entriesToInsert = mutableListOf<EntryEntity>()
        for (entry in parsed.entries) {
            if (existingEntryIds.contains(entry.id)) {
                entriesSkipped++
                continue
            }
            if (existingFingerprints.contains(entry.fingerprint) && entry.fingerprint.isNotBlank()) {
                entriesSkipped++
                warnings += "Entry ${entry.id} looks identical to one already in the book; skipped."
                continue
            }
            if (!people.byId(entry.personId).let { it != null || parsed.people.any { p -> p.id == entry.personId } }) {
                warnings += "Entry ${entry.id} refers to a person that is not in this file; skipped."
                entriesSkipped++
                continue
            }
            entriesToInsert += entry
            entriesAdded++
        }
        if (entriesToInsert.isNotEmpty()) entries.insertAll(entriesToInsert)

        var categoriesAdded = 0
        for (category in parsed.categories) {
            if (categories.byKey(category.key) == null) {
                categories.upsert(category)
                categoriesAdded++
            }
        }
        var templatesAdded = 0
        for (template in parsed.templates) {
            if (templates.byId(template.id) == null) {
                templates.upsert(template)
                templatesAdded++
            }
        }
        var recurringAdded = 0
        for (rule in parsed.recurring) {
            if (recurring.byId(rule.id) == null) {
                recurring.upsert(rule)
                recurringAdded++
            }
        }
        var remindersAdded = 0
        for (reminder in parsed.reminders) {
            if (reminders.byId(reminder.id) == null) {
                reminders.upsert(reminder)
                remindersAdded++
            }
        }
        for (preset in parsed.filterPresets) presets.upsert(preset)
        for (attachment in parsed.attachments) {
            if (attachments.forEntry(attachment.entryId).none { it.id == attachment.id }) {
                attachments.insert(attachment)
            }
        }

        parsed.settings?.let { applyImportedSettings(it) }

        log(
            "BACKUP_IMPORTED", "BACKUP", "",
            "$mode: +$peopleAdded people, +$entriesAdded entries, $entriesSkipped skipped, " +
                "${parsed.convertedPayments} payments converted",
        )
        return ImportReport(
            mode = mode,
            peopleAdded = peopleAdded,
            peopleUpdated = peopleUpdated,
            entriesAdded = entriesAdded,
            entriesSkipped = entriesSkipped,
            convertedPayments = parsed.convertedPayments,
            categoriesAdded = categoriesAdded,
            templatesAdded = templatesAdded,
            recurringAdded = recurringAdded,
            remindersAdded = remindersAdded,
            attachmentsNoted = parsed.attachments.size,
            warnings = warnings.distinct(),
            errors = errors,
        )
    }

    /** Applies a parsed CSV, creating people that do not exist yet. */
    suspend fun importCsv(result: CsvParseResult): ImportReport {
        val existing = people.allActive().associate { Text.foldKey(it.name) to it.id }
        val (newPeople, newEntries) = CsvCodec.toEntities(result, existing, clock.nowMillis())
        val warnings = result.warnings.toMutableList()
        if (result.invalidRows.isNotEmpty()) {
            warnings += "${result.invalidRows.size} rows could not be read and were skipped."
            result.invalidRows.take(10).forEach { row ->
                warnings += "Line ${row.lineNumber}: ${row.errors.joinToString("; ")}"
            }
        }
        val existingFingerprints = entries.allFingerprints().toSet()
        val existingIds = entries.allIncludingDeleted().map { it.id }.toSet()
        val toInsert = newEntries.filter { it.id !in existingIds && it.fingerprint !in existingFingerprints }
        val skipped = newEntries.size - toInsert.size
        if (newPeople.isNotEmpty()) people.insertAll(newPeople)
        if (toInsert.isNotEmpty()) entries.insertAll(toInsert)
        log("CSV_IMPORTED", "BACKUP", "", "+${newPeople.size} people, +${toInsert.size} entries, $skipped skipped")
        return ImportReport(
            mode = ImportMode.MERGE,
            peopleAdded = newPeople.size,
            peopleUpdated = 0,
            entriesAdded = toInsert.size,
            entriesSkipped = skipped,
            convertedPayments = toInsert.count { it.kind == EntryKind.SETTLEMENT.storage },
            categoriesAdded = 0,
            templatesAdded = 0,
            recurringAdded = 0,
            remindersAdded = 0,
            attachmentsNoted = 0,
            warnings = warnings.distinct(),
            errors = result.errors,
        )
    }

    private suspend fun applyImportedSettings(imported: V2Settings) {
        val current = settings.load()
        val next = current.copy(
            currency = imported.currency?.takeIf { it.isNotBlank() } ?: current.currency,
            themeMode = imported.themeMode?.let { com.sarim.khata.data.ThemeMode.fromStorage(it) } ?: current.themeMode,
            dynamicColor = imported.dynamicColor ?: current.dynamicColor,
            accentIndex = imported.accentIndex ?: current.accentIndex,
            fontScale = imported.fontScale ?: current.fontScale,
            hideAmounts = imported.hideAmounts ?: current.hideAmounts,
            highContrast = imported.highContrast ?: current.highContrast,
            reduceMotion = imported.reduceMotion ?: current.reduceMotion,
            density = imported.density?.let { Density.fromStorage(it) } ?: current.density,
            language = imported.language ?: current.language,
            autoBackup = imported.autoBackup?.let { AutoBackupFrequency.fromStorage(it) } ?: current.autoBackup,
            autoBackupKeep = imported.autoBackupKeep ?: current.autoBackupKeep,
            digestEnabled = imported.digestEnabled ?: current.digestEnabled,
            digestTime = imported.digestTime ?: current.digestTime,
            quietHoursStart = imported.quietHoursStart ?: current.quietHoursStart,
            quietHoursEnd = imported.quietHoursEnd ?: current.quietHoursEnd,
            notificationPrivacy = imported.notificationPrivacy
                ?.let { NotificationPrivacy.fromStorage(it) } ?: current.notificationPrivacy,
            onboardingDone = imported.onboardingDone ?: current.onboardingDone,
        )
        // A PIN hash is never taken from a file: it would let a backup unlock the app.
        settings.write(next.copy(pinHash = current.pinHash, lockEnabled = current.lockEnabled))
    }

    // ---- Export -----------------------------------------------------------

    suspend fun exportV1(): String = BackupCodec.toV1Json(
        people = people.allActive(),
        entries = entries.all(),
        settings = currentSettingsForBackup(),
    )

    suspend fun exportV2(): String = BackupCodec.toV2Json(
        people = people.allActive(),
        entries = entries.all(),
        categories = categories.all(),
        templates = templates.all(),
        recurring = recurring.all(),
        reminders = reminders.active(),
        presets = presets.all(),
        attachments = attachments.all(),
        settings = currentSettingsForBackup(),
        exportedAt = clock.nowMillis(),
    )

    suspend fun exportCsv(personId: String? = null): String {
        val allPeople = people.allActive().associateBy { it.id }
        val names = customCategoryNames()
        val scope = if (personId == null) entries.all() else entries.forPerson(personId)
        val byPerson = scope.groupBy { it.personId }
        val rows = mutableListOf<CsvCodec.ExportRow>()
        for ((pid, personEntries) in byPerson) {
            val person = allPeople[pid] ?: continue
            val allocation = Ledger.allocate(personEntries.map { it.toLedgerEntry() })
            personEntries.sortedWith(compareBy({ it.date }, { it.createdAt })).forEach { entry ->
                val a = allocation[entry.id]
                val paid = a?.paid ?: 0L
                val remaining = a?.remaining ?: entry.amount
                rows += CsvCodec.ExportRow(
                    date = entry.date,
                    personName = person.name,
                    direction = Direction.fromStorage(entry.direction),
                    category = entry.category,
                    tags = Json.decodeList(entry.tags),
                    note = entry.note,
                    amount = entry.amount,
                    paid = paid,
                    remaining = remaining,
                    dueDate = entry.dueDate,
                    settled = remaining <= 0L && entry.amount > 0L,
                )
            }
        }
        return CsvCodec.write(rows.sortedWith(compareBy({ it.date }, { it.personName })), names)
    }

    suspend fun currentSettingsForBackup(): V2Settings {
        val s = settings.load()
        return V2Settings(
            currency = s.currency,
            themeMode = s.themeMode.storage,
            dynamicColor = s.dynamicColor,
            accentIndex = s.accentIndex,
            fontScale = s.fontScale,
            hideAmounts = s.hideAmounts,
            highContrast = s.highContrast,
            reduceMotion = s.reduceMotion,
            density = s.density.storage,
            language = s.language,
            lockEnabled = s.lockEnabled,
            lockTimeoutSeconds = s.lockTimeoutSeconds,
            biometricEnabled = s.biometricEnabled,
            autoBackup = s.autoBackup.storage,
            autoBackupKeep = s.autoBackupKeep,
            digestEnabled = s.digestEnabled,
            digestTime = s.digestTime,
            quietHoursStart = s.quietHoursStart,
            quietHoursEnd = s.quietHoursEnd,
            notificationPrivacy = s.notificationPrivacy.storage,
            onboardingDone = s.onboardingDone,
        )
    }

    // ---- Maintenance ------------------------------------------------------

    suspend fun wipe() {
        db.maintenanceDao().wipeAll(
            people, entries, items, attachments, categories, reminders, recurring, templates, audit, presets, settingsDao,
        )
    }

    suspend fun wipeEverything() {
        wipe()
        log("DATA_WIPED", "BOOK", "", "All data deleted")
    }

    suspend fun integrityCheck(): String {
        val sb = StringBuilder()
        val cursor = db.openHelper.readableDatabase.query("PRAGMA integrity_check")
        cursor.use {
            while (it.moveToNext()) sb.appendLine(it.getString(0))
        }
        return sb.toString().trim()
    }

    suspend fun vacuum() {
        db.openHelper.writableDatabase.query("VACUUM").use { it.moveToFirst() }
        log("DATABASE_VACUUM", "BOOK", "", "Vacuumed")
    }

    suspend fun pruneAudit(keepDays: Int = 365) {
        audit.prune(clock.nowMillis() - keepDays * 86_400_000L)
    }

    suspend fun storageUsage(backupDirBytes: Long = 0L, backupCount: Int = 0): StorageUsage {
        val dbFile = db.openHelper.readableDatabase.path?.let { java.io.File(it) }
        return StorageUsage(
            databaseBytes = dbFile?.length() ?: 0L,
            attachmentBytes = attachments.totalBytes(),
            attachmentCount = attachments.count(),
            entryCount = entries.count(),
            personCount = people.countVisible(),
            auditRows = audit.count(),
            backupBytes = backupDirBytes,
            backupCount = backupCount,
        )
    }

    suspend fun duplicateCandidates(): List<Pair<EntryEntity, EntryEntity>> {
        val all = entries.all()
        val byFingerprint = all.filter { it.fingerprint.isNotBlank() }.groupBy { it.fingerprint }
        val pairs = mutableListOf<Pair<EntryEntity, EntryEntity>>()
        byFingerprint.values.filter { it.size > 1 }.forEach { group ->
            val sorted = group.sortedBy { it.createdAt }
            pairs += sorted[0] to sorted[1]
        }
        return pairs
    }

    suspend fun peopleWithSimilarNames(): List<Pair<PersonEntity, PersonEntity>> {
        val all = people.allActive()
        val pairs = mutableListOf<Pair<PersonEntity, PersonEntity>>()
        for (i in all.indices) {
            for (j in i + 1 until all.size) {
                if (Text.namesLookAlike(all[i].name, all[j].name)) pairs += all[i] to all[j]
            }
        }
        return pairs
    }

    // ---- Audit ------------------------------------------------------------

    private suspend fun log(
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
        before: String? = null,
        after: String? = null,
    ) {
        audit.insert(
            AuditLogEntity(
                action = action,
                entityType = entityType,
                entityId = entityId,
                summary = summary,
                beforeJson = before,
                afterJson = after,
                createdAt = clock.nowMillis(),
            )
        )
    }

    suspend fun auditFor(type: String, id: String): List<AuditLogEntity> = audit.forEntity(type, id)

    suspend fun clearAudit() = audit.deleteAll()

    // ---- Helpers ----------------------------------------------------------

    /** Ledger rows for a person, newest first, with the running balance attached. */
    suspend fun ledgerRows(personId: String, attachmentCounts: Map<String, Int> = emptyMap()): List<LedgerRow> {
        val name = personName(personId)
        return Ledger.runningBalanceNewestFirst(ledgerEntriesFor(personId)).map { row ->
            LedgerRow(
                entry = row.entry.let { e ->
                    EntryEntity(
                        id = e.id,
                        personId = e.personId,
                        amount = e.amount,
                        direction = e.direction.storage,
                        kind = e.kind.storage,
                        category = e.category,
                        tags = Json.encodeList(e.tags),
                        note = e.note,
                        date = e.date,
                        dueDate = e.dueDate,
                        createdAt = e.createdAt,
                        updatedAt = e.createdAt,
                        links = Json.encodeList(e.links),
                        splitGroupId = e.splitGroupId,
                        recurringRuleId = e.recurringRuleId,
                    )
                },
                personName = name,
                runningBalance = row.runningBalance,
                paid = row.paid,
                remaining = row.remaining,
                attachmentCount = attachmentCounts[row.entry.id] ?: 0,
            )
        }
    }

    /** Ledger rows for the whole book, newest first. */
    suspend fun allLedgerRows(): List<LedgerRow> {
        val names = people.allActive().associate { it.id to it.name }
        val all = entries.all().map { it.toLedgerEntry() }
        val attachmentCounts = attachments.all().groupingBy { it.entryId }.eachCount()
        return Ledger.runningBalanceNewestFirst(all).map { row ->
            LedgerRow(
                entry = row.entry.let { e ->
                    EntryEntity(
                        id = e.id,
                        personId = e.personId,
                        amount = e.amount,
                        direction = e.direction.storage,
                        kind = e.kind.storage,
                        category = e.category,
                        tags = Json.encodeList(e.tags),
                        note = e.note,
                        date = e.date,
                        dueDate = e.dueDate,
                        createdAt = e.createdAt,
                        updatedAt = e.createdAt,
                        links = Json.encodeList(e.links),
                        splitGroupId = e.splitGroupId,
                        recurringRuleId = e.recurringRuleId,
                    )
                },
                personName = names[row.entry.personId].orEmpty(),
                runningBalance = row.runningBalance,
                paid = row.paid,
                remaining = row.remaining,
                attachmentCount = attachmentCounts[row.entry.id] ?: 0,
            )
        }
    }

    fun observeBalance(personId: String): Flow<Long> =
        entries.observeForPerson(personId).map { list -> Ledger.balance(list.map { it.toLedgerEntry() }) }
}
