package com.sarim.khata.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sarim.khata.KhataApp
import com.sarim.khata.backup.BackupCodec
import com.sarim.khata.backup.CsvCodec
import com.sarim.khata.backup.CsvParseResult
import com.sarim.khata.backup.ImportMode
import com.sarim.khata.backup.ImportPreview
import com.sarim.khata.backup.ImportReport
import com.sarim.khata.backup.ParsedBackup
import com.sarim.khata.backup.toEntityRow as backupToEntityRow
import com.sarim.khata.backup.toLedgerEntry as backupToLedgerEntry
import com.sarim.khata.data.AppSettings
import com.sarim.khata.data.EntryDraft
import com.sarim.khata.data.LedgerRow
import com.sarim.khata.data.PersonDraft
import com.sarim.khata.data.PersonWithBalance
import com.sarim.khata.data.Repository
import com.sarim.khata.data.StorageUsage
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryFilter
import com.sarim.khata.domain.EntryGroup
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.EntrySort
import com.sarim.khata.domain.ItemDraft
import com.sarim.khata.domain.ItemState
import com.sarim.khata.domain.Ledger
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.PersonFilter
import com.sarim.khata.domain.PersonSort
import com.sarim.khata.domain.SplitMethod
import com.sarim.khata.domain.SplitParticipant
import com.sarim.khata.domain.SplitResult
import com.sarim.khata.domain.Split
import com.sarim.khata.domain.Text
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/** Everything the home screen renders. */
data class HomeState(
    val people: List<PersonWithBalance> = emptyList(),
    val query: String = "",
    val filter: PersonFilter = PersonFilter.ALL,
    val sort: PersonSort = PersonSort.MOST_UNSETTLED,
    val isLoading: Boolean = true,
) {
    val totalGave: Long get() = people.sumOf { it.gave }
    val totalTook: Long get() = people.sumOf { it.took }
    val net: Long get() = totalGave - totalTook
    val owesMeCount: Int get() = people.count { it.net > 0L }
    val iOweCount: Int get() = people.count { it.net < 0L }
    val settledCount: Int get() = people.count { it.net == 0L }

    /** People with a due date in the past, for the "needs attention" row. */
    val overdue: List<PersonWithBalance> get() = people.filter { it.overdueCount > 0 }

    val visible: List<PersonWithBalance>
        get() {
            val filtered = people.filter { row ->
                val matchesFilter = when (filter) {
                    PersonFilter.ALL -> true
                    PersonFilter.OWES_ME -> row.net > 0L
                    PersonFilter.I_OWE -> row.net < 0L
                    PersonFilter.SETTLED -> row.net == 0L
                    PersonFilter.FAVOURITE -> row.person.favorite
                    PersonFilter.ARCHIVED -> false
                }
                matchesFilter && Text.matchesAllWords(row.person.name, query)
            }
            return when (sort) {
                // Most unsettled first, in either direction: whoever you owe 3000 ranks
                // above whoever owes you 100, because both are money still moving. A
                // signed sort would bury the person you owe most at the bottom.
                PersonSort.MOST_UNSETTLED -> filtered.sortedWith(
                    compareByDescending<PersonWithBalance> { it.person.favorite }
                        .thenByDescending { kotlin.math.abs(it.net) }
                        .thenBy { it.person.name.lowercase() }
                )
                PersonSort.BALANCE_DESC -> filtered.sortedWith(
                    compareByDescending<PersonWithBalance> { it.person.favorite }
                        .thenByDescending { it.net }
                        .thenBy { it.person.name.lowercase() }
                )
                PersonSort.BALANCE_ASC -> filtered.sortedWith(
                    compareByDescending<PersonWithBalance> { it.person.favorite }
                        .thenBy { it.net }
                        .thenBy { it.person.name.lowercase() }
                )
                PersonSort.NAME -> filtered.sortedWith(
                    compareByDescending<PersonWithBalance> { it.person.favorite }
                        .thenBy { it.person.name.lowercase() }
                )
                PersonSort.RECENT -> filtered.sortedWith(
                    compareByDescending<PersonWithBalance> { it.person.favorite }
                        .thenByDescending { it.lastDate ?: Long.MIN_VALUE }
                )
                PersonSort.OLDEST -> filtered.sortedWith(
                    compareByDescending<PersonWithBalance> { it.person.favorite }
                        .thenBy { it.firstDate ?: Long.MAX_VALUE }
                )
                PersonSort.ENTRY_COUNT -> filtered.sortedWith(
                    compareByDescending<PersonWithBalance> { it.person.favorite }
                        .thenByDescending { it.entryCount }
                )
            }
        }
}

/** Everything one person's screen renders. */
data class PersonState(
    val person: com.sarim.khata.data.PersonEntity? = null,
    /** Newest first, each row carrying the running balance that follows it. */
    val rows: List<LedgerRow> = emptyList(),
    val query: String = "",
    val isLoading: Boolean = true,
) {
    /**
     * The current balance.
     *
     * [rows] is newest-first and each row's `runningBalance` is cumulative, so the
     * final balance is the *first* row's value. Taking the last row would give the
     * balance after the very first entry instead.
     */
    val balance: Long get() = rows.firstOrNull()?.runningBalance ?: 0L
    val gave: Long get() = rows.filter { it.entry.direction == Direction.GAVE.storage }.sumOf { it.entry.amount }
    val took: Long get() = rows.filter { it.entry.direction == Direction.TOOK.storage }.sumOf { it.entry.amount }
    val visibleRows: List<LedgerRow>
        get() = if (query.isBlank()) rows else rows.filter { row ->
            Text.matchesAllWords(
                buildString {
                    append(row.entry.note).append(' ')
                    append(row.entry.category).append(' ')
                    append(com.sarim.khata.data.Json.decodeList(row.entry.tags).joinToString(" ")).append(' ')
                    append(Money.toPlain(row.entry.amount))
                },
                query,
            )
        }
}

/** Everything the ledger tab renders. */
data class LedgerState(
    val rows: List<LedgerRow> = emptyList(),
    val filter: EntryFilter = EntryFilter(),
    val presets: List<com.sarim.khata.data.FilterPresetEntity> = emptyList(),
    val selected: Set<String> = emptySet(),
    val isLoading: Boolean = true,
) {
    val filtered: List<LedgerRow>
        get() {
            val attachmentIds = rows.filter { it.attachmentCount > 0 }.map { it.entry.id }.toSet()
            return rows.filter { row ->
                filter.matches(row.entry.toLedger(), attachmentIds)
            }
        }
    val gave: Long get() = filtered.filter { it.entry.direction == Direction.GAVE.storage }.sumOf { it.entry.amount }
    val took: Long get() = filtered.filter { it.entry.direction == Direction.TOOK.storage }.sumOf { it.entry.amount }
    val net: Long get() = gave - took
    val selectionMode: Boolean get() = selected.isNotEmpty()
}

/** What the entry editor is working on. */
data class EntryEditorState(
    val id: String? = null,
    val personId: String = "",
    val personName: String = "",
    val amountText: String = "",
    val direction: Direction = Direction.GAVE,
    val category: String = Categories.FOOD,
    val tags: List<String> = emptyList(),
    val note: String = "",
    val date: Long = DateUtil.todayEpochDay(),
    val dueDate: Long? = null,
    val kind: EntryKind = EntryKind.NORMAL,
    val links: List<String> = emptyList(),
    val currentBalance: Long = 0L,
    val recentTags: List<String> = emptyList(),
    val recentAmounts: List<Long> = emptyList(),
    val allTags: List<String> = emptyList(),
    val customCategories: List<com.sarim.khata.data.CategoryEntity> = emptyList(),
    val error: String? = null,
    val saved: Boolean = false,
) {
    val amount: Long? get() = Money.parse(amountText)
    val isNew: Boolean get() = id == null
    val canSave: Boolean get() = (amount ?: 0L) > 0L && personId.isNotBlank()
    val needsPerson: Boolean get() = personId.isBlank()
    val previewBalance: Long get() = amount?.let { Ledger.previewBalance(currentBalance, it, direction) } ?: currentBalance
    val verdict get() = amount?.let { Ledger.previewVerdict(currentBalance, it, direction) }
}

/** What a pending import looks like before the user commits. */
data class ImportState(
    val fileName: String = "",
    val parsed: ParsedBackup? = null,
    val csv: CsvParseResult? = null,
    val preview: ImportPreview? = null,
    val mode: ImportMode = ImportMode.MERGE,
    val report: ImportReport? = null,
    val isBusy: Boolean = false,
    val error: String? = null,
)

/** A short message for the snackbar. */
data class UiMessage(val text: String, val actionLabel: String? = null, val action: (() -> Unit)? = null)

/**
 * One ViewModel for the whole app.
 *
 * The screens are simple enough that a single state holder avoids a web of
 * cross-ViewModel communication, and every mutation is a suspend call into the
 * repository followed by a refresh of the flows the UI already observes.
 */
class KhataViewModel(app: Application) : AndroidViewModel(app) {

    private val repository: Repository = (app as KhataApp).repository

    val settings: StateFlow<AppSettings> = repository.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val homeQuery = MutableStateFlow("")
    private val homeFilter = MutableStateFlow(PersonFilter.ALL)
    private val homeSort = MutableStateFlow(PersonSort.MOST_UNSETTLED)

    val home: StateFlow<HomeState> = combine(
        repository.observePeopleWithBalances(),
        homeQuery,
        homeFilter,
        homeSort,
    ) { people, query, filter, sort ->
        HomeState(people, query, filter, sort, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    private val ledgerFilter = MutableStateFlow(EntryFilter())
    private val ledgerSelected = MutableStateFlow<Set<String>>(emptySet())

    /**
     * Every active entry, for Search and Reports.
     *
     * Separate from [ledger] because those screens need the whole book regardless of
     * whatever filter the Ledger tab happens to be showing.
     */
    val searchableEntries = repository.observeAllEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ledger: StateFlow<LedgerState> = combine(
        repository.observeAllEntries(),
        repository.observePeople(),
        ledgerFilter,
        repository.observePresets(),
        ledgerSelected,
    ) { _, _, filter, presets, selected ->
        // The repository already counts every entry's attachments when it builds
        // the book-wide rows, so those counts reach the list instead of being lost.
        // Without them the attach badge never shows and the attachments filter has
        // no ids to match against.
        val rows = repository.allLedgerRows()
        LedgerState(rows, filter, presets, selected, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LedgerState())

    private val personQueries = MutableStateFlow<Map<String, String>>(emptyMap())

    /**
     * One state holder per person, created on first use and kept for the life of the
     * ViewModel. Only touched from the main thread, so a plain map is enough.
     */
    private val personRows = mutableMapOf<String, MutableStateFlow<PersonState>>()

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()

    private val _import = MutableStateFlow(ImportState())
    val import: StateFlow<ImportState> = _import.asStateFlow()

    private val _editor = MutableStateFlow(EntryEditorState())
    val editor: StateFlow<EntryEditorState> = _editor.asStateFlow()

    private val _storage = MutableStateFlow<StorageUsage?>(null)
    val storage: StateFlow<StorageUsage?> = _storage.asStateFlow()

    private val _integrity = MutableStateFlow<String?>(null)
    val integrity: StateFlow<String?> = _integrity.asStateFlow()

    private val _duplicates = MutableStateFlow<List<Pair<com.sarim.khata.data.EntryEntity, com.sarim.khata.data.EntryEntity>>>(emptyList())
    val duplicates: StateFlow<List<Pair<com.sarim.khata.data.EntryEntity, com.sarim.khata.data.EntryEntity>>> = _duplicates.asStateFlow()

    private val _similarPeople = MutableStateFlow<List<Pair<com.sarim.khata.data.PersonEntity, com.sarim.khata.data.PersonEntity>>>(emptyList())
    val similarPeople: StateFlow<List<Pair<com.sarim.khata.data.PersonEntity, com.sarim.khata.data.PersonEntity>>> = _similarPeople.asStateFlow()

    val deletedEntries = repository.observeDeletedEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val deletedPeople = repository.observeDeletedPeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val archivedPeople = repository.observeArchivedPeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val categories = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val reminders = repository.observeReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recurring = repository.observeRecurring()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val templates = repository.observeTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val auditLog = repository.observeAudit()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Debug-only: creates one lent thing and one borrowed thing, then reports what
     * the stuff list holds, so an automated run can verify the feature.
     */
    fun debugItemsScenario(onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val people = repository.allPeople()
                val first = people.firstOrNull() ?: error("No people in the book")
                val second = people.getOrNull(1) ?: first
                repository.addItem(
                    ItemDraft(
                        personId = first.id,
                        name = "Cordless drill",
                        description = "With two batteries",
                        state = ItemState.LENT,
                        condition = "good",
                        estimatedValue = 1200000L,
                        quantity = 1,
                        note = "for the shelf",
                        tags = listOf("tools"),
                    )
                )
                repository.addItem(
                    ItemDraft(
                        personId = second.id,
                        name = "USB-C charger",
                        state = ItemState.BORROWED,
                        quantity = 1,
                    )
                )
                val rows = repository.allItems()
                val summary = repository.itemSummary()
                "ITEMS-OK total=${rows.size} lentOut=${summary.lentOut} " +
                    "borrowedIn=${summary.borrowedIn} overdue=${summary.overdue} | " +
                    rows.joinToString(", ") { "${it.name}:${it.state.storage}:${it.personName}" }
            }.getOrElse { "ITEMS-FAILED ${it.message}" }.also(onResult)
        }
    }

    // ---- Trash ------------------------------------------------------------

    val trashedEntries = repository.observeTrashedEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val trashedPeople = repository.observeTrashedPeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun restoreTrashedEntry(id: String) {
        viewModelScope.launch {
            repository.restoreEntry(id)
            say("Restored")
        }
    }

    fun restoreTrashedPerson(id: String) {
        viewModelScope.launch {
            repository.restorePerson(id)
            say("Restored")
        }
    }

    fun purgeEntry(id: String) {
        viewModelScope.launch {
            repository.purgeEntry(id)
            say("Deleted forever")
        }
    }

    fun purgePerson(id: String) {
        viewModelScope.launch {
            repository.purgePerson(id)
            say("Deleted forever")
        }
    }

    fun applyTemplate(template: com.sarim.khata.data.TemplateEntity) {
        startNewEntry(
            personId = template.personId.orEmpty(),
            direction = Direction.fromStorage(template.direction),
        )
        _editor.value = _editor.value.copy(
            amountText = template.amount?.let { Money.toPlain(it) } ?: "",
            category = template.category,
            note = template.note,
            tags = com.sarim.khata.data.Json.decodeList(template.tags),
        )
    }

    fun toggleRecurring(id: String, active: Boolean) {
        viewModelScope.launch {
            repository.setRecurringActive(id, active)
            say(if (active) "Resumed" else "Paused")
        }
    }

    /** Creates a recurring rule from the editor sheet. */
    fun createRecurring(
        personId: String,
        amount: Long,
        direction: String,
        unit: String,
        interval: Int,
        nextDate: Long,
        note: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repository.addRecurringRule(
                    personId = personId,
                    amount = amount,
                    direction = Direction.fromStorage(direction),
                    category = Categories.OTHER,
                    tags = emptyList(),
                    note = note.trim(),
                    unit = runCatching { com.sarim.khata.domain.RecurrenceUnit.valueOf(unit) }
                        .getOrDefault(com.sarim.khata.domain.RecurrenceUnit.MONTHLY),
                    interval = interval.coerceAtLeast(1),
                    nextDate = nextDate,
                )
            }.onSuccess { say("Rule added") }
                .onFailure { say(it.message ?: "Could not add that rule") }
        }
    }

    /** Creates a reminder from the editor sheet. */
    fun createReminder(title: String, fireAtMillis: Long, personId: String?) {
        viewModelScope.launch {
            runCatching {
                repository.addReminder(
                    title = title.trim(),
                    fireAt = fireAtMillis,
                    type = if (personId != null) "PERSON" else "GENERAL",
                    personId = personId,
                )
            }.onSuccess { say("Reminder set") }
                .onFailure { say(it.message ?: "Could not set that reminder") }
        }
    }

    /**
     * Runs the things that have to happen when the app opens but which nothing else
     * triggers: an automatic backup when one is due, and any recurring rule whose date
     * has arrived.
     *
     * Without this the "automatic backup" setting and the recurring rules were both
     * decorative - the code existed and was never called.
     */
    fun onAppOpened() {
        runAutoBackupIfDue()
        runRecurringIfDue()
    }

    private fun runRecurringIfDue() {
        viewModelScope.launch {
            runCatching { repository.runDueRecurring() }
                .onSuccess { posted ->
                    if (posted > 0) {
                        say("Posted $posted recurring ${if (posted == 1) "entry" else "entries"}")
                    }
                }
        }
    }

    /**
     * Saves the current editor contents as a reusable template.
     *
     * Called from the entry editor, which is the only place the fields exist.
     */
    fun saveCurrentAsTemplate(name: String) {
        val state = _editor.value
        val amount = state.amount
        viewModelScope.launch {
            runCatching {
                repository.saveTemplate(
                    name = name.trim(),
                    personId = state.personId.ifBlank { null },
                    amount = amount,
                    direction = state.direction,
                    category = state.category,
                    tags = state.tags,
                    note = state.note,
                )
            }.onSuccess { say("Saved as a template") }
                .onFailure { say(it.message ?: "Could not save that template") }
        }
    }

    /**
     * Runs an automatic backup now, if a folder has been chosen.
     *
     * Reports the real outcome rather than assuming success: a backup that silently
     * fails is worse than one that never ran, because the user believes they are safe.
     */
    fun backupNow() {
        viewModelScope.launch {
            val current = settings.value
            if (current.autoBackupFolderUri.isBlank()) {
                say("Choose a backup folder first")
                return@launch
            }
            val result = com.sarim.khata.backup.AutoBackup.runNow(
                context = getApplication(),
                repository = repository,
                settings = current,
            )
            say(result)
        }
    }

    /** Called at startup: runs an automatic backup when one is due. */
    fun runAutoBackupIfDue() {
        viewModelScope.launch {
            // `settings` is a StateFlow over the database, so on a cold start its first
            // value is still the default - which has a blank folder URI. Reading `.value`
            // here bailed out before the real settings had loaded, so the automatic
            // backup never ran. Waiting for the first real emission fixes that.
            val current = settings.filter { it.loaded }.first()
            if (current.autoBackupFolderUri.isBlank()) return@launch
            if (!com.sarim.khata.backup.AutoBackup.isDue(current, System.currentTimeMillis())) return@launch
            com.sarim.khata.backup.AutoBackup.runNow(
                context = getApplication(),
                repository = repository,
                settings = current,
            )
        }
    }

    fun runDueRecurring() {
        viewModelScope.launch {
            val posted = repository.runDueRecurring()
            say(if (posted > 0) "Posted $posted ${if (posted == 1) "entry" else "entries"}" else "Nothing is due")
        }
    }

    fun clearAuditLog() {
        viewModelScope.launch {
            repository.clearAudit()
            say("History cleared")
        }
    }

    fun checkIntegrity() {
        viewModelScope.launch {
            _integrity.value = repository.integrityCheck()
        }
    }

    val items: StateFlow<List<com.sarim.khata.domain.ItemRow>> = repository.observeItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- Stuff ------------------------------------------------------------

    fun addItem(draft: com.sarim.khata.domain.ItemDraft) {
        viewModelScope.launch {
            runCatching { repository.addItem(draft) }
                .onSuccess { say("Added ${draft.name.trim()}") }
                .onFailure { say(it.message ?: "Could not add that") }
        }
    }

    fun markItemReturned(id: String) {
        viewModelScope.launch {
            repository.markItemReturned(id)
            say("Marked as returned")
        }
    }

    fun markItemNotReturned(id: String) {
        viewModelScope.launch {
            repository.markItemNotReturned(id)
            say("Marked as out again")
        }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch {
            repository.deleteItem(id)
            say("Deleted", "Undo") { viewModelScope.launch { repository.restoreItem(id) } }
        }
    }

    // ---- Home -------------------------------------------------------------

    fun setHomeQuery(value: String) {
        homeQuery.value = value
    }

    fun setHomeFilter(value: PersonFilter) {
        homeFilter.value = value
    }

    fun setHomeSort(value: PersonSort) {
        homeSort.value = value
    }

    // ---- People -----------------------------------------------------------

    fun personState(personId: String): StateFlow<PersonState> =
        personRows.getOrPut(personId) {
            MutableStateFlow(PersonState(isLoading = true)).also { flow ->
                viewModelScope.launch {
                    combine(
                        repository.observePerson(personId),
                        repository.observeEntries(personId),
                    ) { person, entries -> person to entries }
                        .collect { (person, entries) ->
                            // The repository's row builder takes the attachment counts, so
                            // they are passed in rather than thrown away: the badge on a
                            // row only means something when the count is real.
                            val entryIds = entries.map { it.id }.toSet()
                            val attachmentCounts = repository.attachmentIds()
                                .filter { it in entryIds }
                                .associateWith { repository.attachmentsFor(it).size }
                            val rows = repository.ledgerRows(personId, attachmentCounts)
                            val query = personQueries.value[personId].orEmpty()
                            flow.value = PersonState(person, rows, query, isLoading = false)
                        }
                }
            }
        }

    fun setPersonQuery(personId: String, value: String) {
        personQueries.value = personQueries.value + (personId to value)
        personRows[personId]?.let { flow ->
            flow.value = flow.value.copy(query = value)
        }
    }

    /** Loads one stored person for the editor. */
    suspend fun loadPersonForEdit(id: String): com.sarim.khata.data.PersonEntity? =
        repository.person(id)

    fun addPerson(draft: PersonDraft, onDone: (String) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.addPerson(draft) }
                .onSuccess { id ->
                    say("Added ${draft.name.trim()}")
                    onDone(id)
                }
                .onFailure { say(it.message ?: "Could not add that person") }
        }
    }

    fun updatePerson(id: String, draft: PersonDraft, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repository.updatePerson(id, draft) }
                .onSuccess {
                    say("Saved")
                    onDone()
                }
                .onFailure { say(it.message ?: "Could not save") }
        }
    }

    fun deletePerson(id: String) {
        viewModelScope.launch {
            val name = repository.personName(id)
            repository.deletePerson(id)
            say("Deleted $name", "Undo") { viewModelScope.launch { repository.restorePerson(id) } }
        }
    }

    fun setArchived(id: String, archived: Boolean) {
        viewModelScope.launch {
            repository.setArchived(id, archived)
            say(if (archived) "Archived" else "Unarchived")
        }
    }

    fun setFavorite(id: String, favorite: Boolean) {
        viewModelScope.launch { repository.setFavorite(id, favorite) }
    }

    fun setPinnedNote(id: String, note: String) {
        viewModelScope.launch { repository.setPinnedNote(id, note) }
    }

    fun mergePeople(fromId: String, intoId: String) {
        viewModelScope.launch {
            val moved = repository.mergePeople(fromId, intoId)
            say("Merged; $moved entries moved")
        }
    }

    /** Everyone who can be picked for an entry, for the person chooser. */
    val people: StateFlow<List<com.sarim.khata.data.PersonEntity>> = repository.observePeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- Entries ----------------------------------------------------------

    /**
     * Opens the editor for a new entry.
     *
     * [personId] may be blank, in which case the editor shows a person chooser and
     * the entry cannot be saved until one is picked.
     */
    fun startNewEntry(
        personId: String,
        direction: Direction? = null,
        amountText: String = "",
        kind: EntryKind = EntryKind.NORMAL,
    ) {
        viewModelScope.launch {
            val person = if (personId.isBlank()) null else repository.person(personId)
            val settings = settings.value
            val balance = if (personId.isBlank()) 0L else repository.balanceOf(personId)
            _editor.value = EntryEditorState(
                personId = personId,
                personName = person?.name.orEmpty(),
                amountText = amountText,
                direction = direction ?: person?.defaultDirection?.let { Direction.fromStorageOrNull(it) }
                    ?: settings.defaultDirection,
                // The person's own default wins; otherwise leave it unset so the
                // editor asks rather than silently filing everything under Food.
                category = person?.defaultCategory ?: "",
                tags = person?.defaultTags?.let { com.sarim.khata.data.Json.decodeList(it) } ?: emptyList(),
                date = DateUtil.todayEpochDay(),
                currentBalance = balance,
                recentTags = repository.allTags().take(12),
                allTags = repository.allTags(),
                recentAmounts = repository.recentAmounts(6),
                customCategories = repository.allCategories(),
            )
        }
    }

    /** Picks the person for the entry being edited, loading their balance and defaults. */
    fun editorPickPerson(personId: String) {
        viewModelScope.launch {
            val person = repository.person(personId) ?: return@launch
            val state = _editor.value
            _editor.value = state.copy(
                personId = personId,
                personName = person.name,
                currentBalance = repository.balanceOf(personId),
                category = state.category.ifBlank { person.defaultCategory ?: "" },
                tags = state.tags.ifEmpty {
                    person.defaultTags?.let { com.sarim.khata.data.Json.decodeList(it) } ?: emptyList()
                },
                error = null,
            )
        }
    }

    fun startEditEntry(entryId: String) {
        viewModelScope.launch {
            val entry = repository.entry(entryId) ?: return@launch
            val person = repository.person(entry.personId)
            val balance = repository.balanceOf(entry.personId) -
                (if (entry.kind != EntryKind.NOTE.storage) Direction.fromStorage(entry.direction).sign * entry.amount else 0L)
            _editor.value = EntryEditorState(
                id = entry.id,
                personId = entry.personId,
                personName = person?.name.orEmpty(),
                amountText = Money.toPlain(entry.amount).removeSuffix(".00"),
                direction = Direction.fromStorage(entry.direction),
                category = entry.category,
                tags = com.sarim.khata.data.Json.decodeList(entry.tags),
                note = entry.note,
                date = entry.date,
                dueDate = entry.dueDate,
                kind = EntryKind.fromStorage(entry.kind),
                links = com.sarim.khata.data.Json.decodeList(entry.links),
                currentBalance = balance,
                recentTags = repository.allTags().take(12),
                allTags = repository.allTags(),
                recentAmounts = repository.recentAmounts(6),
                customCategories = repository.allCategories(),
            )
        }
    }

    fun editorUpdate(transform: (EntryEditorState) -> EntryEditorState) {
        _editor.value = transform(_editor.value)
    }

    fun saveEditor(addAnother: Boolean = false) {
        val state = _editor.value
        val amount = state.amount
        if (amount == null || amount <= 0L) {
            _editor.value = state.copy(error = "Enter an amount greater than zero.")
            return
        }
        if (state.personId.isBlank()) {
            _editor.value = state.copy(error = "Choose a person first.")
            return
        }
        viewModelScope.launch {
            val draft = EntryDraft(
                personId = state.personId,
                amount = amount,
                direction = state.direction,
                category = state.category,
                tags = state.tags,
                note = state.note,
                date = state.date,
                dueDate = state.dueDate,
                kind = state.kind,
                links = state.links,
            )
            if (state.isNew) {
                repository.addEntry(draft)
                say(if (state.direction == Direction.GAVE) "Added: I gave" else "Added: I took")
            } else {
                repository.updateEntry(state.id!!, draft)
                say("Saved")
            }
            if (addAnother) {
                val balance = repository.balanceOf(state.personId)
                _editor.value = state.copy(
                    id = null,
                    amountText = "",
                    note = "",
                    tags = state.tags,
                    date = DateUtil.todayEpochDay(),
                    dueDate = null,
                    links = emptyList(),
                    currentBalance = balance,
                    error = null,
                )
            } else {
                _editor.value = state.copy(saved = true, error = null)
            }
        }
    }

    fun clearEditor() {
        _editor.value = EntryEditorState()
    }

    /** Posts one entry straight away, used by the reminders' notification actions. */
    fun postEntryNow(personId: String, amount: Long, direction: Direction, note: String = "") {
        viewModelScope.launch {
            repository.addQuickEntry(personId, amount, direction, note)
            say(if (direction == Direction.GAVE) "Added: I gave" else "Added: I took")
        }
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            repository.deleteEntry(id)
            say("Entry deleted", "Undo") { viewModelScope.launch { repository.restoreEntry(id) } }
        }
    }

    fun duplicateEntry(id: String) {
        viewModelScope.launch {
            repository.duplicateEntry(id)
            say("Duplicated to today")
        }
    }

    fun flipDirection(id: String) {
        viewModelScope.launch {
            repository.flipDirection(id)
            say("Direction flipped")
        }
    }

    /** The core add-as-you-go action: post the opposite entry for the whole balance. */
    fun settleInFull(personId: String) {
        viewModelScope.launch {
            val id = repository.settleInFull(personId)
            say(if (id != null) "Settled in full" else "Already settled")
        }
    }

    fun settleAmount(personId: String, amount: Long) {
        viewModelScope.launch {
            val id = repository.settleAmount(personId, amount)
            say(if (id != null) "Settlement added" else "Nothing to settle")
        }
    }

    fun repayEntry(entryId: String, amount: Long? = null) {
        viewModelScope.launch {
            val id = repository.repayEntry(entryId, amount)
            say(if (id != null) "Repayment added" else "Could not add that repayment")
        }
    }

    fun restoreEntry(id: String) {
        viewModelScope.launch { repository.restoreEntry(id) }
    }

    fun permanentlyDeleteEntry(id: String) {
        viewModelScope.launch { repository.permanentlyDeleteEntry(id) }
    }

    fun restorePerson(id: String) {
        viewModelScope.launch { repository.restorePerson(id) }
    }

    fun permanentlyDeletePerson(id: String) {
        viewModelScope.launch { repository.permanentlyDeletePerson(id) }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyEntryTrash()
            repository.emptyPeopleTrash()
            say("Trash emptied")
        }
    }

    // ---- Ledger -----------------------------------------------------------

    fun setLedgerFilter(filter: EntryFilter) {
        ledgerFilter.value = filter
    }

    fun updateLedgerFilter(transform: (EntryFilter) -> EntryFilter) {
        ledgerFilter.value = transform(ledgerFilter.value)
    }

    fun toggleSelection(id: String) {
        ledgerSelected.value = ledgerSelected.value.let { if (it.contains(id)) it - id else it + id }
    }

    fun clearSelection() {
        ledgerSelected.value = emptySet()
    }

    fun bulkDelete() {
        val ids = ledgerSelected.value.toList()
        viewModelScope.launch {
            repository.deleteEntries(ids)
            ledgerSelected.value = emptySet()
            say("${ids.size} deleted", "Undo") { viewModelScope.launch { repository.restoreEntries(ids) } }
        }
    }

    fun bulkSetCategory(category: String) {
        val ids = ledgerSelected.value.toList()
        viewModelScope.launch {
            repository.bulkSetCategory(ids, category)
            ledgerSelected.value = emptySet()
            say("Category updated")
        }
    }

    fun bulkSetDate(date: Long) {
        val ids = ledgerSelected.value.toList()
        viewModelScope.launch {
            repository.bulkSetDate(ids, date)
            ledgerSelected.value = emptySet()
            say("Date updated")
        }
    }

    fun bulkAddTag(tag: String) {
        val ids = ledgerSelected.value.toList()
        viewModelScope.launch {
            repository.bulkAddTag(ids, tag)
            ledgerSelected.value = emptySet()
            say("Tag added")
        }
    }

    fun bulkMove(personId: String) {
        val ids = ledgerSelected.value.toList()
        viewModelScope.launch {
            repository.bulkMove(ids, personId)
            ledgerSelected.value = emptySet()
            say("Moved")
        }
    }

    fun savePreset(name: String) {
        viewModelScope.launch {
            repository.savePreset(name, BackupCodec.toCompactJson(ledgerFilter.value))
            say("Filter saved")
        }
    }

    fun applyPreset(json: String) {
        val filter = BackupCodec.PRETTY_GSON.fromJson(json, EntryFilter::class.java) ?: return
        ledgerFilter.value = filter
    }

    fun deletePreset(id: String) {
        viewModelScope.launch { repository.deletePreset(id) }
    }

    // ---- Split ------------------------------------------------------------

    fun previewSplit(total: Long, method: SplitMethod, participants: List<SplitParticipant>, payerId: String?): SplitResult =
        Split.compute(total, method, participants, payerId)

    fun postSplit(total: Long, method: SplitMethod, participants: List<SplitParticipant>, payerId: String?) {
        viewModelScope.launch {
            val result = Split.compute(total, method, participants, payerId)
            val groupId = java.util.UUID.randomUUID().toString()
            Split.entriesFor(result).forEach { draft ->
                repository.addEntry(
                    EntryDraft(
                        personId = draft.personId,
                        amount = draft.amount,
                        direction = draft.direction,
                        category = Categories.FOOD,
                        note = draft.note,
                        date = draft.date,
                        kind = EntryKind.SPLIT,
                        splitGroupId = groupId,
                    )
                )
            }
            say("Split into ${result.shares.size} entries")
        }
    }

    // ---- Import / export --------------------------------------------------

    fun previewImportFromText(fileName: String, text: String) {
        val isCsv = fileName.lowercase().endsWith(".csv") ||
            text.trimStart().startsWith("Date,") || text.contains("\r\nPerson,")
        if (isCsv) {
            val result = CsvCodec.parse(text)
            val (people, entries) = CsvCodec.toEntities(result)
            _import.value = ImportState(
                fileName = fileName,
                csv = result,
                preview = ImportPreview(
                    fileName = fileName,
                    version = 0,
                    peopleCount = people.size,
                    entryCount = entries.size,
                    convertedPayments = entries.count { it.kind == EntryKind.SETTLEMENT.storage },
                    netBalance = entries.sumOf { Direction.fromStorage(it.direction).sign * it.amount },
                    newPeople = people.map { it.name },
                    alreadyPresentPeople = emptyList(),
                    newEntryCount = entries.size,
                    duplicateEntryCount = 0,
                    perPerson = people.map { p ->
                        Triple(
                            p.name,
                            entries.count { it.personId == p.id },
                            entries.filter { it.personId == p.id }
                                .sumOf { Direction.fromStorage(it.direction).sign * it.amount },
                        )
                    },
                    warnings = result.warnings,
                    errors = result.errors,
                ),
            )
            return
        }
        val parsed = BackupCodec.parse(text)
        viewModelScope.launch {
            val existingNames = repository.allPeople().map { Text.foldKey(it.name) }.toSet()
            val existingFingerprints = repository.allEntries().map { it.fingerprint }.toSet()
            val names = parsed.people.associate { it.id to it.name }
            val perPerson = parsed.people.map { p ->
                val rows = parsed.entries.filter { it.personId == p.id }
                Triple(
                    p.name,
                    rows.size,
                    rows.sumOf { Direction.fromStorage(it.direction).sign * it.amount },
                )
            }
            _import.value = ImportState(
                fileName = fileName,
                parsed = parsed,
                preview = ImportPreview(
                    fileName = fileName,
                    version = parsed.version,
                    peopleCount = parsed.people.size,
                    entryCount = parsed.entries.size,
                    convertedPayments = parsed.convertedPayments,
                    netBalance = parsed.netBalance,
                    newPeople = parsed.people.filterNot { existingNames.contains(Text.foldKey(it.name)) }.map { it.name },
                    alreadyPresentPeople = parsed.people.filter { existingNames.contains(Text.foldKey(it.name)) }.map { it.name },
                    newEntryCount = parsed.entries.count { it.fingerprint !in existingFingerprints },
                    duplicateEntryCount = parsed.entries.count { it.fingerprint in existingFingerprints },
                    perPerson = perPerson,
                    warnings = parsed.warnings,
                    errors = parsed.errors,
                ),
            )
        }
    }

    fun readUriForImport(uri: Uri) {
        viewModelScope.launch {
            _import.value = ImportState(isBusy = true)
            runCatching {
                val resolver = getApplication<Application>().contentResolver
                val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: "backup.json"
                val text = resolver.openInputStream(uri)?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8)
                } ?: error("Could not open that file.")
                name to text
            }.onSuccess { (name, text) -> previewImportFromText(name, text) }
                .onFailure { _import.value = ImportState(error = it.message ?: "Could not read that file.") }
        }
    }

    fun setImportMode(mode: ImportMode) {
        _import.value = _import.value.copy(mode = mode)
    }

    fun commitImport() {
        val state = _import.value
        viewModelScope.launch {
            _import.value = state.copy(isBusy = true)
            val report = when {
                state.csv != null -> repository.importCsv(state.csv)
                state.parsed != null -> repository.importBackup(state.parsed, state.mode)
                else -> null
            }
            _import.value = state.copy(report = report, isBusy = false)
            if (report?.isSuccess == true) {
                say("Imported ${report.entriesAdded} entries for ${report.peopleAdded} people")
            }
        }
    }

    fun clearImport() {
        _import.value = ImportState()
    }

    /**
     * Debug-only: walks the add-as-you-go example the user gave (give 300, then add
     * 300 as "I took") against a throwaway person and reports each balance.
     */
    fun debugSettleScenario(onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val personId = repository.addPerson(
                    PersonDraft(name = "Verify Scenario", colorIndex = 2)
                )
                repository.addEntry(
                    EntryDraft(
                        personId = personId,
                        amount = 30000L,
                        direction = Direction.GAVE,
                        category = Categories.LOAN,
                        note = "gave 300",
                    )
                )
                val afterGave = repository.balanceOf(personId)
                repository.settleInFull(personId)
                val afterSettle = repository.balanceOf(personId)
                val entries = repository.entriesFor(personId)
                repository.deletePerson(personId)
                "SCENARIO gave=30000 balanceAfterGave=$afterGave " +
                    "balanceAfterTook300=$afterSettle entries=${entries.size} " +
                    "directions=${entries.joinToString(",") { it.direction + ":" + it.amount }}"
            }.getOrElse { "SCENARIO-FAILED ${it.message}" }.also(onResult)
        }
    }

    /**
     * Debug-only: writes the whole book to a JSON file the shell can read, so an
     * automated run can verify the database without trusting the app's own report.
     */
    fun debugDumpBook(path: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val people = repository.allPeople()
                val entries = repository.allEntries()
                val json = BackupCodec.toV2Json(people, entries)
                File(path).writeText(json, Charsets.UTF_8)
                "DUMP-OK people=${people.size} entries=${entries.size} path=$path"
            }.getOrElse { "DUMP-FAILED ${it.message}" }.also(onResult)
        }
    }

    /**
     * Debug-only: imports a file already on the device and reports the result as a
     * one-line string. The path may be a `content://` URI (which is what the real
     * picker produces) or a plain file path. Used by the on-device verification run.
     */
    fun debugImportFromPath(path: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val text = runCatching {
                val resolver = getApplication<Application>().contentResolver
                if (path.startsWith("content://") || path.startsWith("file://")) {
                    val uri = Uri.parse(path)
                    resolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                        ?: error("Could not open $path")
                } else {
                    File(path).readText(Charsets.UTF_8)
                }
            }.getOrElse {
                onResult("IMPORT-FAILED cannot read $path: ${it.message}")
                return@launch
            }
            val parsed = BackupCodec.parse(text)
            if (!parsed.isValid) {
                onResult("IMPORT-FAILED ${parsed.errors.joinToString("; ")}")
                return@launch
            }
            val report = repository.importBackup(parsed, ImportMode.REPLACE)
            val balances = parsed.people.associate { it.id to it.name }
                .map { (id, name) -> name to repository.balanceOf(id) }
                .sortedBy { it.first }
            val detail = balances.joinToString(", ") { (name, net) -> "$name=$net" }
            onResult(
                "IMPORT-OK people=${report.peopleAdded} entries=${report.entriesAdded} " +
                    "converted=${report.convertedPayments} skipped=${report.entriesSkipped} | $detail"
            )
        }
    }

    /**
     * Builds a person statement and hands it to the share sheet.
     *
     * `format` is `text`, `pdf` or `csv`. The statement is always derived from the
     * same rows the person screen shows, so the numbers cannot disagree.
     */
    /**
     * Shares the whole book as a plain-text report.
     *
     * Named after the report the user was looking at, so the shared file says what it is.
     */
    fun shareWholeBook(reportLabel: String) {
        viewModelScope.launch {
            runCatching {
                val context = getApplication<Application>()
                val book = repository.allPeople()
                val entries = repository.allEntries()
                val current = settings.value
                val text = com.sarim.khata.report.TextExporter.wholeBook(
                    people = book,
                    entries = entries,
                    symbol = current.currencySymbol,
                    title = reportLabel,
                )
                val file = com.sarim.khata.report.TextExporter.write(
                    context,
                    text,
                    "khata-${reportLabel.lowercase().replace(' ', '-')}.txt",
                )
                val intent = com.sarim.khata.report.Share.file(
                    context,
                    file,
                    "text/plain",
                    "Khata — $reportLabel",
                )
                startShare(intent, "Share the report")
            }.onFailure { say(it.message ?: "Could not export that report") }
        }
    }

    fun shareStatement(personId: String, format: String) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val person = repository.person(personId) ?: return@launch
            val settings = settings.value
            when (format) {
                "csv" -> exportCsv(personId) { name, text ->
                    val file = File(context.filesDir, "exports").apply { mkdirs() }.let { File(it, name) }
                    file.writeText(text, Charsets.UTF_8)
                    startShare(
                        com.sarim.khata.report.Share.file(context, file, "text/csv", "Khata — ${person.name}"),
                        "CSV ready"
                    )
                }
                "pdf" -> runCatching {
                    val rows = repository.ledgerRows(personId)
                    val data = com.sarim.khata.report.StatementBuilder.fromRows(
                        personName = person.name,
                        currencySymbol = settings.currencySymbol,
                        rows = rows,
                    )
                    val file = com.sarim.khata.report.PdfExporter.writeStatement(
                        context,
                        data,
                        "khata-${Text.foldKey(person.name).replace(' ', '-')}.pdf",
                    )
                    startShare(
                        com.sarim.khata.report.Share.file(context, file, "application/pdf", "Khata — ${person.name}"),
                        "PDF ready",
                    )
                }.onFailure { say("Could not build the PDF: ${it.message}") }
                else -> runCatching {
                    val rows = repository.ledgerRows(personId)
                    val data = com.sarim.khata.report.StatementBuilder.fromRows(
                        personName = person.name,
                        currencySymbol = settings.currencySymbol,
                        rows = rows,
                    )
                    val text = com.sarim.khata.report.TextExporter.statement(data)
                    startShare(
                        com.sarim.khata.report.Share.text(context, text, "Khata — ${person.name}"),
                        "Statement ready",
                    )
                }.onFailure { say("Could not build the statement: ${it.message}") }
            }
        }
    }

    /**
     * Renders a person's balance as a flash-card image and hands it to the share
     * sheet. The card carries the name, the figure and which way it goes — nothing
     * else from the ledger.
     */
    fun shareCard(personId: String) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val person = repository.person(personId) ?: return@launch
            val settings = settings.value
            val entries = repository.entriesFor(personId)
            val balance = com.sarim.khata.domain.Ledger.balance(entries.map { it.toLedger() })
            runCatching {
                val data = com.sarim.khata.report.ShareCardData(
                    personName = person.name,
                    balance = balance,
                    currencySymbol = settings.currencySymbol,
                    gave = entries.filter { it.direction == Direction.GAVE.storage }.sumOf { it.amount },
                    took = entries.filter { it.direction == Direction.TOOK.storage }.sumOf { it.amount },
                    entryCount = entries.size,
                    lastDate = entries.maxOfOrNull { it.date },
                    note = person.note,
                )
                val file = com.sarim.khata.report.ShareCardRenderer.write(
                    context,
                    data,
                    "khata-card-${Text.foldKey(person.name).replace(' ', '-')}.png",
                )
                startShare(
                    com.sarim.khata.report.Share.file(
                        context,
                        file,
                        "image/png",
                        "Khata — ${person.name}",
                    ),
                    "Share card ready",
                )
            }.onFailure { say("Could not build the card: ${it.message}") }
        }
    }

    /**
     * Debug-only: writes a share card to a path the shell can read, so an automated
     * run can check the image without going through the share sheet.
     */
    fun debugRenderCard(personId: String, path: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val context = getApplication<Application>()
                val person = repository.person(personId) ?: error("No such person")
                val settings = settings.value
                val entries = repository.entriesFor(personId)
                val data = com.sarim.khata.report.ShareCardData(
                    personName = person.name,
                    balance = com.sarim.khata.domain.Ledger.balance(entries.map { it.toLedger() }),
                    currencySymbol = settings.currencySymbol,
                    gave = entries.filter { it.direction == Direction.GAVE.storage }.sumOf { it.amount },
                    took = entries.filter { it.direction == Direction.TOOK.storage }.sumOf { it.amount },
                    entryCount = entries.size,
                    lastDate = entries.maxOfOrNull { it.date },
                    note = person.note,
                )
                val bitmap = com.sarim.khata.report.ShareCardRenderer.render(data)
                val file = File(path)
                file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                val w = bitmap.width
                val h = bitmap.height
                bitmap.recycle()
                "CARD-OK ${w}x${h} bytes=${file.length()} name=${person.name} balance=${data.balance}"
            }.getOrElse { "CARD-FAILED ${it.message}" }.also(onResult)
        }
    }

    /**
     * Debug-only: builds the share-card intent and reports what it carries, so an
     * automated run can confirm the receiver gets an image rather than an archive.
     */
    fun debugShareIntentReport(personId: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val context = getApplication<Application>()
                val person = repository.person(personId) ?: error("No such person")
                val settings = settings.value
                val entries = repository.entriesFor(personId)
                val data = com.sarim.khata.report.ShareCardData(
                    personName = person.name,
                    balance = com.sarim.khata.domain.Ledger.balance(entries.map { it.toLedger() }),
                    currencySymbol = settings.currencySymbol,
                    gave = entries.filter { it.direction == Direction.GAVE.storage }.sumOf { it.amount },
                    took = entries.filter { it.direction == Direction.TOOK.storage }.sumOf { it.amount },
                    entryCount = entries.size,
                    lastDate = entries.maxOfOrNull { it.date },
                    note = person.note,
                )
                val file = com.sarim.khata.report.ShareCardRenderer.write(
                    context,
                    data,
                    "khata-card-${Text.foldKey(person.name).replace(' ', '-')}.png",
                )
                val intent = com.sarim.khata.report.Share.file(
                    context,
                    file,
                    "image/png",
                    "Khata — ${person.name}",
                )
                val stream = intent.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM)
                val hasClip = intent.clipData != null
                val grant = intent.flags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION != 0
                val magic = file.readBytes().take(4).joinToString("") { "%02x".format(it) }
                "SHARE-OK type=${intent.type} stream=${stream?.scheme} clipData=$hasClip " +
                    "grantRead=$grant file=${file.name} bytes=${file.length()} magic=$magic " +
                    "ext=${file.extension}"
            }.getOrElse { "SHARE-FAILED ${it.message}" }.also(onResult)
        }
    }

    /** Copies a person's balance to the clipboard. */
    fun copyBalance(personId: String) {
        viewModelScope.launch {
            val balance = repository.balanceOf(personId)
            val settings = settings.value
            val label = when {
                balance > 0L -> "They owe you ${settings.currencySymbol} ${Money.toGrouped(balance)}"
                balance < 0L -> "You owe them ${settings.currencySymbol} ${Money.toGrouped(-balance)}"
                else -> "Settled"
            }
            val context = getApplication<Application>()
            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                as? android.content.ClipboardManager
            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Khata balance", label))
            say("Copied: $label")
        }
    }

    private fun startShare(intent: android.content.Intent, readyMessage: String) {
        val context = getApplication<Application>()
        // The chooser needs the grant too, or the app the user picks cannot read the
        // file and may fall back to sending it as an archive.
        val chooser = android.content.Intent.createChooser(intent, readyMessage).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            intent.clipData?.let { clipData = it }
        }
        runCatching { context.startActivity(chooser) }
            .onFailure { say("No app available to share with") }
    }

    fun exportV1(onReady: (String, String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportV1()
            onReady("khata-backup-${DateUtil.iso(DateUtil.todayEpochDay())}.json", json)
        }
    }

    fun exportV2(onReady: (String, String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportV2()
            onReady("khata-backup-v2-${DateUtil.iso(DateUtil.todayEpochDay())}.json", json)
        }
    }

    fun exportCsv(personId: String? = null, onReady: (String, String) -> Unit) {
        viewModelScope.launch {
            val csv = repository.exportCsv(personId)
            val name = if (personId == null) {
                "khata-${DateUtil.iso(DateUtil.todayEpochDay())}.csv"
            } else {
                "khata-${Text.foldKey(repository.personName(personId)).replace(' ', '-')}.csv"
            }
            onReady(name, csv)
        }
    }

    // ---- Categories, templates, recurring, reminders ----------------------

    fun addCategory(name: String) {
        viewModelScope.launch { repository.addCategory(name); say("Category added") }
    }

    fun renameCategory(key: String, name: String) {
        viewModelScope.launch { repository.renameCategory(key, name) }
    }

    fun deleteCategory(key: String) {
        viewModelScope.launch { repository.deleteCategory(key) }
    }

    fun saveTemplate(name: String, personId: String?, amount: Long?, direction: Direction, category: String, tags: List<String>, note: String) {
        viewModelScope.launch {
            repository.saveTemplate(name, personId, amount, direction, category, tags, note)
            say("Template saved")
        }
    }

    fun deleteTemplate(id: String) {
        viewModelScope.launch { repository.deleteTemplate(id) }
    }

    fun addRecurring(
        personId: String,
        amount: Long,
        direction: Direction,
        category: String,
        tags: List<String>,
        note: String,
        unit: com.sarim.khata.domain.RecurrenceUnit,
        interval: Int,
        nextDate: Long,
    ) {
        viewModelScope.launch {
            repository.addRecurringRule(personId, amount, direction, category, tags, note, unit, interval, nextDate)
            say("Recurring entry created")
        }
    }

    fun setRecurringActive(id: String, active: Boolean) {
        viewModelScope.launch { repository.setRecurringActive(id, active) }
    }

    fun skipRecurring(id: String) {
        viewModelScope.launch { repository.skipNextOccurrence(id); say("Next occurrence skipped") }
    }

    fun deleteRecurring(id: String) {
        viewModelScope.launch { repository.deleteRecurringRule(id) }
    }

    fun runRecurringNow() {
        viewModelScope.launch {
            val posted = repository.runDueRecurring()
            say(if (posted == 0) "Nothing due" else "Posted $posted entries")
        }
    }

    fun addReminder(title: String, fireAt: Long, type: String = "PERSON", personId: String? = null, entryId: String? = null) {
        viewModelScope.launch {
            repository.addReminder(title, fireAt, type, entryId, personId)
            say("Reminder set")
        }
    }

    fun snoozeReminder(id: String, until: Long) {
        viewModelScope.launch { repository.snoozeReminder(id, until) }
    }

    fun completeReminder(id: String) {
        viewModelScope.launch { repository.completeReminder(id) }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch { repository.deleteReminder(id) }
    }

    // ---- Settings ---------------------------------------------------------

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.settings.update(transform) }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            repository.settings.update { it.copy(pinHash = com.sarim.khata.security.AppLock.hashPin(pin), lockEnabled = true) }
            say("App lock on")
        }
    }

    fun disableLock() {
        viewModelScope.launch {
            repository.settings.update { it.copy(pinHash = "", lockEnabled = false, biometricEnabled = false) }
            say("App lock off")
        }
    }

    fun wipeEverything() {
        viewModelScope.launch {
            repository.wipeEverything()
            say("All data deleted")
        }
    }

    // ---- Maintenance ------------------------------------------------------

    /** A small demo book, used by onboarding when there is nothing to import. */
    fun createSampleBook() {
        viewModelScope.launch {
            val today = DateUtil.todayEpochDay()
            val ali = repository.addPerson(
                PersonDraft(name = "Ali", note = "Sample person", colorIndex = 0)
            )
            val sara = repository.addPerson(
                PersonDraft(name = "Sara", note = "Sample person", colorIndex = 1)
            )
            repository.addEntry(
                EntryDraft(
                    personId = ali,
                    amount = 30000L,
                    direction = Direction.GAVE,
                    category = Categories.LOAN,
                    note = "Sample: I gave 300",
                    date = today - 7,
                )
            )
            repository.addEntry(
                EntryDraft(
                    personId = ali,
                    amount = 30000L,
                    direction = Direction.TOOK,
                    category = Categories.LOAN,
                    note = "Sample: Ali paid it back",
                    date = today - 1,
                    kind = EntryKind.SETTLEMENT,
                )
            )
            repository.addEntry(
                EntryDraft(
                    personId = sara,
                    amount = 12000L,
                    direction = Direction.GAVE,
                    category = Categories.FOOD,
                    tags = listOf("nashta"),
                    note = "Sample: breakfast",
                    date = today - 3,
                )
            )
            say("Sample book created")
        }
    }

    fun refreshStorage(backupDir: File?) {
        viewModelScope.launch {
            val files = backupDir?.listFiles()?.filter { it.isFile } ?: emptyList()
            _storage.value = repository.storageUsage(files.sumOf { it.length() }, files.size)
        }
    }

    fun runIntegrityCheck() {
        viewModelScope.launch { _integrity.value = repository.integrityCheck() }
    }

    fun vacuum() {
        viewModelScope.launch {
            repository.vacuum()
            say("Database optimised")
        }
    }

    fun findDuplicates() {
        viewModelScope.launch { _duplicates.value = repository.duplicateCandidates() }
    }

    fun findSimilarPeople() {
        viewModelScope.launch { _similarPeople.value = repository.peopleWithSimilarNames() }
    }


    fun deleteDuplicate(id: String) {
        viewModelScope.launch { repository.deleteEntry(id); findDuplicates() }
    }

    fun pruneAudit() {
        viewModelScope.launch { repository.pruneAudit() }
    }

    fun clearAudit() {
        viewModelScope.launch { repository.clearAudit() }
    }

    // ---- Messages ---------------------------------------------------------

    fun say(text: String, actionLabel: String? = null, action: (() -> Unit)? = null) {
        _message.value = UiMessage(text, actionLabel, action)
    }

    fun consumeMessage() {
        _message.value = null
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
}

/** Re-exported so screens do not import the backup package for one function. */
fun com.sarim.khata.data.EntryEntity.toLedger(): com.sarim.khata.domain.LedgerEntry =
    this.backupToLedgerEntry()

/** The other direction, used when the ledger list builds its rows. */
fun com.sarim.khata.domain.LedgerEntry.toRowEntity(): com.sarim.khata.data.EntryEntity =
    this.backupToEntityRow()
