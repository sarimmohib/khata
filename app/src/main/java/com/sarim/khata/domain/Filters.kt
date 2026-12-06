package com.sarim.khata.domain

/** How the ledger list is sorted. */
enum class EntrySort(val label: String) {
    DATE_DESC("Newest first"),
    DATE_ASC("Oldest first"),
    AMOUNT_DESC("Largest first"),
    AMOUNT_ASC("Smallest first"),
    PERSON("By person"),
}

/** How the ledger list is grouped. */
enum class EntryGroup(val label: String) {
    NONE("No grouping"),
    DAY("By day"),
    WEEK("By week"),
    MONTH("By month"),
    PERSON("By person"),
    CATEGORY("By category"),
}

/** How the people list is sorted. */
enum class PersonSort(val label: String) {
    /** Default: whoever has the most money still moving, owed either way. */
    MOST_UNSETTLED("Most unsettled"),
    BALANCE_DESC("They owe me most"),
    BALANCE_ASC("I owe them most"),
    NAME("Name"),
    RECENT("Recent activity"),
    OLDEST("Oldest balance"),
    ENTRY_COUNT("Most entries"),
}

/** Which side of the book the people list shows. */
enum class PersonFilter(val label: String) {
    ALL("Everyone"),
    OWES_ME("Owes me"),
    I_OWE("I owe"),
    SETTLED("Settled"),
    FAVOURITE("Favourites"),
    ARCHIVED("Archived"),
}

/** Every filter the ledger screen can apply. Serializable as JSON for presets. */
data class EntryFilter(
    val personId: String? = null,
    val direction: Direction? = null,
    val category: String? = null,
    val tag: String? = null,
    val kind: EntryKind? = null,
    val query: String = "",
    val fromDate: Long? = null,
    val toDate: Long? = null,
    val minAmount: Long? = null,
    val maxAmount: Long? = null,
    val onlyWithDueDate: Boolean = false,
    val onlyOverdue: Boolean = false,
    val onlyWithAttachments: Boolean = false,
    val onlySettlements: Boolean = false,
    val sort: EntrySort = EntrySort.DATE_DESC,
    val group: EntryGroup = EntryGroup.NONE,
) {
    val isActive: Boolean
        get() = personId != null || direction != null || category != null || tag != null ||
            kind != null || query.isNotBlank() || fromDate != null || toDate != null ||
            minAmount != null || maxAmount != null || onlyWithDueDate || onlyOverdue ||
            onlyWithAttachments || onlySettlements

    /** How many filters are set, for the "3 filters" badge. */
    val activeCount: Int
        get() = listOf(
            personId != null, direction != null, category != null, tag != null, kind != null,
            query.isNotBlank(), fromDate != null, toDate != null, minAmount != null,
            maxAmount != null, onlyWithDueDate, onlyOverdue, onlyWithAttachments, onlySettlements,
        ).count { it }

    /** Applies the parts that SQL cannot express well (tags are stored as JSON). */
    fun matches(entry: LedgerEntry, attachmentIds: Set<String> = emptySet()): Boolean {
        if (personId != null && entry.personId != personId) return false
        if (direction != null && entry.direction != direction) return false
        if (category != null && !entry.category.equals(category, ignoreCase = true)) return false
        if (kind != null && entry.kind != kind) return false
        if (onlySettlements && entry.kind != EntryKind.SETTLEMENT) return false
        if (tag != null && entry.tags.none { it.equals(tag, ignoreCase = true) }) return false
        if (fromDate != null && entry.date < fromDate) return false
        if (toDate != null && entry.date > toDate) return false
        if (minAmount != null && entry.amount < minAmount) return false
        if (maxAmount != null && entry.amount > maxAmount) return false
        if (onlyWithDueDate && entry.dueDate == null) return false
        if (onlyOverdue && !DateUtil.isOverdue(entry.dueDate)) return false
        if (onlyWithAttachments && !attachmentIds.contains(entry.id)) return false
        if (query.isNotBlank()) {
            val hay = buildString {
                append(entry.note).append(' ')
                append(entry.tags.joinToString(" ")).append(' ')
                append(entry.category).append(' ')
                append(Money.toPlain(entry.amount)).append(' ')
                append(Money.toCompact(entry.amount))
            }
            if (!Text.matchesAllWords(hay, query)) return false
        }
        return true
    }

    fun apply(entries: List<LedgerEntry>, attachmentIds: Set<String> = emptySet()): List<LedgerEntry> =
        entries.filter { matches(it, attachmentIds) }.sortedWith(comparator())

    fun comparator(): Comparator<LedgerEntry> = when (sort) {
        EntrySort.DATE_DESC -> Ledger.OLDEST_FIRST.reversed()
        EntrySort.DATE_ASC -> Ledger.OLDEST_FIRST
        EntrySort.AMOUNT_DESC -> compareByDescending<LedgerEntry> { it.amount }.thenByDescending { it.date }
        EntrySort.AMOUNT_ASC -> compareBy<LedgerEntry> { it.amount }.thenByDescending { it.date }
        EntrySort.PERSON -> compareBy<LedgerEntry> { it.personId }.thenByDescending { it.date }
    }

    /** Group key for the list header, or null when there is no grouping. */
    fun groupKey(entry: LedgerEntry, personNames: Map<String, String>): String? = when (group) {
        EntryGroup.NONE -> null
        EntryGroup.DAY -> DateUtil.iso(entry.date)
        EntryGroup.WEEK -> DateUtil.iso(DateUtil.startOfWeek(entry.date))
        EntryGroup.MONTH -> DateUtil.fromEpochDay(entry.date).let { "${it.year}-${it.monthValue.toString().padStart(2, '0')}" }
        EntryGroup.PERSON -> personNames[entry.personId] ?: entry.personId
        EntryGroup.CATEGORY -> Categories.displayNameFor(entry.category)
    }
}

/** A saved filter, stored as the JSON of [EntryFilter]. */
data class FilterPreset(
    val id: String,
    val name: String,
    val filterJson: String,
    val createdAt: Long,
)
