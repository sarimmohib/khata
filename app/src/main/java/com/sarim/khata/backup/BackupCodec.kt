package com.sarim.khata.backup

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.sarim.khata.data.AttachmentEntity
import com.sarim.khata.data.CategoryEntity
import com.sarim.khata.data.EntryEntity
import com.sarim.khata.data.FilterPresetEntity
import com.sarim.khata.data.Json
import com.sarim.khata.data.PersonEntity
import com.sarim.khata.data.RecurringRuleEntity
import com.sarim.khata.data.ReminderEntity
import com.sarim.khata.data.TemplateEntity
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.Ledger
import com.sarim.khata.domain.LedgerEntry
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.Text
import java.security.MessageDigest

/** How an import should treat what is already in the book. */
enum class ImportMode {
    /** Keep existing rows; skip anything whose id or fingerprint is already present. */
    MERGE,

    /** Delete everything first, then import. The repository backs up before this runs. */
    REPLACE,
}

/** What a parsed file contains, before anything is written. */
data class ParsedBackup(
    val version: Int,
    val people: List<PersonEntity>,
    val entries: List<EntryEntity>,
    val categories: List<CategoryEntity> = emptyList(),
    val templates: List<TemplateEntity> = emptyList(),
    val recurring: List<RecurringRuleEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val filterPresets: List<FilterPresetEntity> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
    val settings: V2Settings? = null,
    /** v1 payments that became opposite-direction entries during parsing. */
    val convertedPayments: Int = 0,
    val warnings: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
) {
    val isValid: Boolean get() = errors.isEmpty()
    val netBalance: Long get() = entries.sumOf { row ->
        val dir = Direction.fromStorageOrNull(row.direction) ?: return@sumOf 0L
        if (EntryKind.fromStorage(row.kind) == EntryKind.NOTE) 0L else dir.sign * row.amount
    }
}

/** What an import actually did. */
data class ImportReport(
    val mode: ImportMode,
    val peopleAdded: Int,
    val peopleUpdated: Int,
    val entriesAdded: Int,
    val entriesSkipped: Int,
    val convertedPayments: Int,
    val categoriesAdded: Int,
    val templatesAdded: Int,
    val recurringAdded: Int,
    val remindersAdded: Int,
    val attachmentsNoted: Int,
    val warnings: List<String>,
    val errors: List<String>,
) {
    val isSuccess: Boolean get() = errors.isEmpty()
    val totalAdded: Int get() = peopleAdded + entriesAdded + categoriesAdded + templatesAdded + recurringAdded
}

/** What a preview shows before the user confirms. */
data class ImportPreview(
    val fileName: String,
    val version: Int,
    val peopleCount: Int,
    val entryCount: Int,
    val convertedPayments: Int,
    val netBalance: Long,
    val newPeople: List<String>,
    val alreadyPresentPeople: List<String>,
    val newEntryCount: Int,
    val duplicateEntryCount: Int,
    val perPerson: List<Triple<String, Int, Long>>,
    val warnings: List<String>,
    val errors: List<String>,
)

/**
 * Reads and writes the backup file.
 *
 * Reading handles v1 (the file the old app wrote) and v2. Writing can produce
 * either: [toV1Json] is byte-compatible with the old app's format, [toV2Json]
 * keeps everything this app knows about.
 *
 * The one conversion that matters: v1 kept repayments in `payments[]` on the
 * original entry. Here they become real entries in the opposite direction, which
 * is the add-as-you-go model. A `LENT` 300 with a 300 payment becomes a `LENT`
 * 300 plus a `BORROWED` 300, and the balance is unchanged.
 */
object BackupCodec {

    val PRETTY_GSON: Gson = GsonBuilder()
        .setPrettyPrinting()
        .disableHtmlEscaping()
        .serializeNulls()
        .create()

    private val COMPACT_GSON: Gson = GsonBuilder().disableHtmlEscaping().create()

    // ---- Reading ----------------------------------------------------------

    /** Parses any supported backup. Returns a [ParsedBackup] whose `errors` say why not. */
    fun parse(json: String): ParsedBackup {
        val warnings = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val root = try {
            JsonParser.parseString(json)
        } catch (e: Exception) {
            return ParsedBackup(0, emptyList(), emptyList(), errors = listOf("Not valid JSON: ${e.message}"))
        }
        if (!root.isJsonObject) {
            return ParsedBackup(0, emptyList(), emptyList(), errors = listOf("Backup must be a JSON object."))
        }
        val obj = root.asJsonObject
        val version = obj.get("version")?.asInt ?: run {
            errors += "Missing \"version\"; treating the file as version 1."
            1
        }
        return when {
            version >= 2 -> parseV2(obj, warnings, errors)
            else -> parseV1(obj, warnings, errors)
        }
    }

    private fun parseV1(obj: JsonObject, warnings: MutableList<String>, errors: MutableList<String>): ParsedBackup {
        val settings = obj.get("settings")?.takeIf { it.isJsonObject }?.let {
            runCatching { PRETTY_GSON.fromJson(it, V2Settings::class.java) }.getOrNull()
        }
        val people = mutableListOf<PersonEntity>()
        val entries = mutableListOf<EntryEntity>()
        var converted = 0
        val seenPersonIds = mutableSetOf<String>()

        obj.get("people")?.takeIf { it.isJsonArray }?.asJsonArray?.forEachIndexed { i, el ->
            val p = runCatching { PRETTY_GSON.fromJson(el, V1Person::class.java) }.getOrNull()
            if (p == null || p.id.isBlank() || p.name.isBlank()) {
                warnings += "Person #$i skipped: missing id or name."
                return@forEachIndexed
            }
            if (!seenPersonIds.add(p.id)) {
                warnings += "Person \"${p.name}\" appears twice with the same id; kept the first."
                return@forEachIndexed
            }
            people += PersonEntity(
                id = p.id,
                name = p.name.trim(),
                note = p.note.orEmpty(),
                phone = "",
                colorIndex = p.colorIndex ?: 0,
                createdAt = p.createdAt ?: 0L,
                updatedAt = p.createdAt ?: 0L,
            )
        }

        obj.get("entries")?.takeIf { it.isJsonArray }?.asJsonArray?.forEachIndexed { i, el ->
            val e = runCatching { PRETTY_GSON.fromJson(el, V1Entry::class.java) }.getOrNull()
            if (e == null || e.id.isBlank()) {
                warnings += "Entry #$i skipped: missing id."
                return@forEachIndexed
            }
            val direction = Direction.fromV1(e.direction)
            if (direction == null) {
                warnings += "Entry ${e.id} skipped: unknown direction \"${e.direction}\"."
                return@forEachIndexed
            }
            if (e.personId.isBlank()) {
                warnings += "Entry ${e.id} skipped: missing personId."
                return@forEachIndexed
            }
            if (e.amount < 0L) {
                warnings += "Entry ${e.id} has a negative amount; stored as-is."
            }
            if (!seenPersonIds.contains(e.personId)) {
                warnings += "Entry ${e.id} refers to an unknown person; it will be dropped unless that person is imported too."
            }
            val category = Categories.fromV1(e.category)
            val tags = e.tags.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
            val created = e.createdAt ?: 0L
            val base = EntryEntity(
                id = e.id,
                personId = e.personId,
                amount = e.amount,
                direction = direction.storage,
                kind = EntryKind.NORMAL.storage,
                category = category,
                tags = Json.encodeList(tags),
                note = e.note.orEmpty(),
                date = e.date,
                dueDate = e.dueDate,
                createdAt = created,
                updatedAt = created,
                links = "[]",
                fingerprint = fingerprint(e.personId, e.amount, direction, e.date, category, tags, e.note.orEmpty()),
            )
            entries += base

            // The add-as-you-go conversion: each v1 payment becomes its own entry in
            // the opposite direction, linked back to the entry it settles.
            e.payments.orEmpty().forEachIndexed { pi, payment ->
                if (payment.amount <= 0L) {
                    warnings += "Payment #$pi on entry ${e.id} has a non-positive amount; skipped."
                    return@forEachIndexed
                }
                val payDate = if (payment.date > 0L) payment.date else e.date
                val payNote = payment.note?.trim().orEmpty()
                val settlement = EntryEntity(
                    id = payment.id.ifBlank { "${e.id}-p$pi" },
                    personId = e.personId,
                    amount = payment.amount,
                    direction = direction.opposite.storage,
                    kind = EntryKind.SETTLEMENT.storage,
                    category = category,
                    tags = Json.encodeList(tags),
                    note = payNote.ifBlank { "Settled" },
                    date = payDate,
                    dueDate = null,
                    createdAt = created + pi + 1,
                    updatedAt = created + pi + 1,
                    links = Json.encodeList(listOf(e.id)),
                    fingerprint = fingerprint(
                        e.personId, payment.amount, direction.opposite, payDate, category, tags,
                        payNote.ifBlank { "Settled" },
                    ),
                )
                entries += settlement
                converted++
            }
        }

        if (people.isEmpty() && entries.isEmpty()) {
            errors += "The file contains no people and no entries."
        }
        return ParsedBackup(
            version = 1,
            people = people,
            entries = entries.filter { seenPersonIds.contains(it.personId) },
            settings = settings,
            convertedPayments = converted,
            warnings = warnings,
            errors = errors,
        )
    }

    private fun parseV2(obj: JsonObject, warnings: MutableList<String>, errors: MutableList<String>): ParsedBackup {
        val settings = obj.get("settings")?.takeIf { it.isJsonObject }?.let {
            runCatching { PRETTY_GSON.fromJson(it, V2Settings::class.java) }.getOrNull()
        }
        val people = mutableListOf<PersonEntity>()
        val entries = mutableListOf<EntryEntity>()
        val categories = mutableListOf<CategoryEntity>()
        val templates = mutableListOf<TemplateEntity>()
        val recurring = mutableListOf<RecurringRuleEntity>()
        val reminders = mutableListOf<ReminderEntity>()
        val presets = mutableListOf<FilterPresetEntity>()
        val attachments = mutableListOf<AttachmentEntity>()
        val seenPersonIds = mutableSetOf<String>()
        var converted = 0

        obj.get("people")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            val p = runCatching { PRETTY_GSON.fromJson(el, V2Person::class.java) }.getOrNull() ?: return@forEach
            if (p.id.isBlank() || p.name.isBlank()) return@forEach
            if (!seenPersonIds.add(p.id)) return@forEach
            people += PersonEntity(
                id = p.id,
                name = p.name.trim(),
                note = p.note.orEmpty(),
                phone = p.phone.orEmpty(),
                colorIndex = p.colorIndex ?: 0,
                createdAt = p.createdAt ?: 0L,
                updatedAt = p.updatedAt ?: p.createdAt ?: 0L,
                archived = p.archived ?: false,
                favorite = p.favorite ?: false,
                pinnedNote = p.pinnedNote.orEmpty(),
                defaultCategory = p.defaultCategory,
                defaultTags = Json.encodeList(p.defaultTags.orEmpty()),
                defaultDirection = Direction.fromStorageOrNull(p.defaultDirection)?.storage,
                messageLanguage = p.messageLanguage ?: "en",
                isPrivate = p.isPrivate ?: false,
                contactLookupKey = p.contactLookupKey,
            )
        }

        obj.get("entries")?.takeIf { it.isJsonArray }?.asJsonArray?.forEachIndexed { i, el ->
            val e = runCatching { PRETTY_GSON.fromJson(el, V2Entry::class.java) }.getOrNull()
            if (e == null || e.id.isBlank()) {
                warnings += "Entry #$i skipped: missing id."
                return@forEachIndexed
            }
            val direction = Direction.fromStorageOrNull(e.direction) ?: Direction.fromV1(e.direction)
            if (direction == null) {
                warnings += "Entry ${e.id} skipped: unknown direction \"${e.direction}\"."
                return@forEachIndexed
            }
            if (e.personId.isBlank()) {
                warnings += "Entry ${e.id} skipped: missing personId."
                return@forEachIndexed
            }
            val category = Categories.fromV1(e.category)
            val tags = e.tags.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
            val note = e.note.orEmpty()
            val kind = EntryKind.fromStorage(e.kind)
            entries += EntryEntity(
                id = e.id,
                personId = e.personId,
                amount = e.amount,
                direction = direction.storage,
                kind = kind.storage,
                category = category,
                tags = Json.encodeList(tags),
                note = note,
                date = e.date,
                dueDate = e.dueDate,
                createdAt = e.createdAt ?: 0L,
                updatedAt = e.updatedAt ?: e.createdAt ?: 0L,
                links = Json.encodeList(e.links.orEmpty()),
                splitGroupId = e.splitGroupId,
                recurringRuleId = e.recurringRuleId,
                fingerprint = e.fingerprint?.takeIf { it.isNotBlank() }
                    ?: fingerprint(e.personId, e.amount, direction, e.date, category, tags, note),
            )
        }

        // A v2 file may still carry v1-style payments if a newer build wrote them.
        obj.get("entries")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            val v1 = runCatching { PRETTY_GSON.fromJson(el, V1Entry::class.java) }.getOrNull() ?: return@forEach
            val direction = Direction.fromV1(v1.direction) ?: return@forEach
            v1.payments.orEmpty().forEachIndexed { pi, payment ->
                if (payment.amount <= 0L) return@forEachIndexed
                if (entries.any { it.id == payment.id }) return@forEachIndexed
                val payDate = if (payment.date > 0L) payment.date else v1.date
                val note = payment.note?.trim().orEmpty().ifBlank { "Settled" }
                val category = Categories.fromV1(v1.category)
                val tags = v1.tags.orEmpty()
                entries += EntryEntity(
                    id = payment.id.ifBlank { "${v1.id}-p$pi" },
                    personId = v1.personId,
                    amount = payment.amount,
                    direction = direction.opposite.storage,
                    kind = EntryKind.SETTLEMENT.storage,
                    category = category,
                    tags = Json.encodeList(tags),
                    note = note,
                    date = payDate,
                    dueDate = null,
                    createdAt = (v1.createdAt ?: 0L) + pi + 1,
                    updatedAt = (v1.createdAt ?: 0L) + pi + 1,
                    links = Json.encodeList(listOf(v1.id)),
                    fingerprint = fingerprint(v1.personId, payment.amount, direction.opposite, payDate, category, tags, note),
                )
                converted++
            }
        }

        obj.get("categories")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            val c = runCatching { PRETTY_GSON.fromJson(el, V2Category::class.java) }.getOrNull() ?: return@forEach
            if (c.key.isBlank()) return@forEach
            categories += CategoryEntity(
                id = c.id.ifBlank { c.key.lowercase() },
                key = c.key.uppercase(),
                displayName = c.displayName.ifBlank { c.key },
                icon = c.icon ?: "category",
                hueDegrees = c.hueDegrees ?: Categories.hueFor(c.key),
                sortOrder = c.sortOrder ?: 100,
            )
        }

        obj.get("templates")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            val t = runCatching { PRETTY_GSON.fromJson(el, V2Template::class.java) }.getOrNull() ?: return@forEach
            if (t.id.isBlank() || t.name.isBlank()) return@forEach
            templates += TemplateEntity(
                id = t.id,
                name = t.name,
                personId = t.personId,
                amount = t.amount,
                direction = (Direction.fromStorageOrNull(t.direction) ?: Direction.GAVE).storage,
                category = Categories.fromV1(t.category),
                tags = Json.encodeList(t.tags.orEmpty()),
                note = t.note.orEmpty(),
                useCount = t.useCount ?: 0,
            )
        }

        obj.get("recurring")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            val r = runCatching { PRETTY_GSON.fromJson(el, V2Recurring::class.java) }.getOrNull() ?: return@forEach
            if (r.id.isBlank() || r.personId.isBlank()) return@forEach
            recurring += RecurringRuleEntity(
                id = r.id,
                personId = r.personId,
                amount = r.amount,
                direction = (Direction.fromStorageOrNull(r.direction) ?: Direction.GAVE).storage,
                category = Categories.fromV1(r.category),
                tags = Json.encodeList(r.tags.orEmpty()),
                note = r.note.orEmpty(),
                unit = r.unit.uppercase(),
                interval = r.interval.coerceAtLeast(1),
                nextDate = r.nextDate,
                endDate = r.endDate,
                active = r.active,
                lastGenerated = r.lastGenerated,
                skipCount = r.skipCount,
            )
        }

        obj.get("reminders")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            val r = runCatching { PRETTY_GSON.fromJson(el, V2Reminder::class.java) }.getOrNull() ?: return@forEach
            if (r.id.isBlank()) return@forEach
            reminders += ReminderEntity(
                id = r.id,
                title = r.title,
                entryId = r.entryId,
                personId = r.personId,
                type = r.type,
                fireAt = r.fireAt,
                timeOfDay = r.timeOfDay,
                repeatDays = r.repeatDays,
                status = r.status,
                snoozedUntil = r.snoozedUntil,
            )
        }

        obj.get("filterPresets")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            val p = runCatching { PRETTY_GSON.fromJson(el, V2FilterPreset::class.java) }.getOrNull() ?: return@forEach
            if (p.id.isBlank()) return@forEach
            presets += FilterPresetEntity(id = p.id, name = p.name, filterJson = p.filterJson)
        }

        obj.get("attachments")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            val a = runCatching { PRETTY_GSON.fromJson(el, V2Attachment::class.java) }.getOrNull() ?: return@forEach
            if (a.id.isBlank() || a.entryId.isBlank()) return@forEach
            attachments += AttachmentEntity(
                id = a.id,
                entryId = a.entryId,
                fileName = a.fileName,
                mimeType = a.mimeType,
                sizeBytes = a.sizeBytes,
                createdAt = 0L,
                caption = a.caption.orEmpty(),
            )
        }

        if (people.isEmpty() && entries.isEmpty()) {
            errors += "The file contains no people and no entries."
        }
        return ParsedBackup(
            version = obj.get("version")?.asInt ?: 2,
            people = people,
            entries = entries.filter { seenPersonIds.contains(it.personId) },
            categories = categories,
            templates = templates,
            recurring = recurring,
            reminders = reminders,
            filterPresets = presets,
            attachments = attachments,
            settings = settings,
            convertedPayments = converted,
            warnings = warnings,
            errors = errors,
        )
    }

    // ---- Writing ----------------------------------------------------------

    /**
     * Writes a file the old app can read: `version: 1`, `LENT`/`BORROWED`,
     * `payments: []` on every entry, amounts in minor units, dates as epoch days.
     */
    fun toV1Json(
        people: List<PersonEntity>,
        entries: List<EntryEntity>,
        settings: V2Settings? = null,
    ): String {
        val backup = V1Backup(
            version = 1,
            settings = V1Settings(
                currency = settings?.currency ?: "PKR",
                themeMode = settings?.themeMode ?: "SYSTEM",
                dynamicColor = settings?.dynamicColor ?: true,
            ),
            people = people.sortedBy { it.createdAt }.map { p ->
                V1Person(
                    id = p.id,
                    name = p.name,
                    note = p.note,
                    colorIndex = p.colorIndex,
                    createdAt = p.createdAt,
                )
            },
            entries = entries.sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id })).map { e ->
                V1Entry(
                    id = e.id,
                    personId = e.personId,
                    amount = e.amount,
                    direction = Direction.fromStorage(e.direction).v1Name,
                    category = e.category,
                    tags = Json.decodeList(e.tags),
                    note = e.note,
                    date = e.date,
                    dueDate = e.dueDate,
                    payments = emptyList(),
                    createdAt = e.createdAt,
                )
            },
        )
        return PRETTY_GSON.toJson(backup)
    }

    /** Writes everything this app knows about. */
    fun toV2Json(
        people: List<PersonEntity>,
        entries: List<EntryEntity>,
        categories: List<CategoryEntity> = emptyList(),
        templates: List<TemplateEntity> = emptyList(),
        recurring: List<RecurringRuleEntity> = emptyList(),
        reminders: List<ReminderEntity> = emptyList(),
        presets: List<FilterPresetEntity> = emptyList(),
        attachments: List<AttachmentEntity> = emptyList(),
        settings: V2Settings? = null,
        exportedAt: Long = System.currentTimeMillis(),
        convertedPayments: Int = 0,
    ): String {
        val ledgerEntries = entries.map { it.toLedgerEntry() }
        val net = Ledger.balance(ledgerEntries)
        val backup = V2Backup(
            version = 2,
            app = "khata",
            exportedAt = exportedAt,
            meta = V2Meta(
                counts = mapOf(
                    "people" to people.size,
                    "entries" to entries.size,
                    "categories" to categories.size,
                    "templates" to templates.size,
                    "recurring" to recurring.size,
                    "reminders" to reminders.size,
                    "attachments" to attachments.size,
                ),
                netBalance = net,
                checksum = checksum(people, entries),
                convertedPayments = convertedPayments,
                note = "Balances are SUM(I gave) - SUM(I took) over entries; a repayment is its own entry.",
            ),
            settings = settings,
            people = people.sortedBy { it.createdAt }.map { p ->
                V2Person(
                    id = p.id,
                    name = p.name,
                    note = p.note,
                    phone = p.phone,
                    colorIndex = p.colorIndex,
                    createdAt = p.createdAt,
                    updatedAt = p.updatedAt,
                    archived = p.archived,
                    favorite = p.favorite,
                    pinnedNote = p.pinnedNote,
                    defaultCategory = p.defaultCategory,
                    defaultTags = Json.decodeList(p.defaultTags),
                    defaultDirection = p.defaultDirection,
                    messageLanguage = p.messageLanguage,
                    isPrivate = p.isPrivate,
                    contactLookupKey = p.contactLookupKey,
                )
            },
            entries = entries.sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id })).map { e ->
                V2Entry(
                    id = e.id,
                    personId = e.personId,
                    amount = e.amount,
                    direction = e.direction,
                    kind = e.kind,
                    category = e.category,
                    tags = Json.decodeList(e.tags),
                    note = e.note,
                    date = e.date,
                    dueDate = e.dueDate,
                    createdAt = e.createdAt,
                    updatedAt = e.updatedAt,
                    links = Json.decodeList(e.links),
                    splitGroupId = e.splitGroupId,
                    recurringRuleId = e.recurringRuleId,
                    fingerprint = e.fingerprint,
                )
            },
            categories = categories.map {
                V2Category(it.id, it.key, it.displayName, it.icon, it.hueDegrees, it.sortOrder)
            },
            templates = templates.map {
                V2Template(
                    it.id, it.name, it.personId, it.amount, it.direction, it.category,
                    Json.decodeList(it.tags), it.note, it.useCount,
                )
            },
            recurring = recurring.map {
                V2Recurring(
                    it.id, it.personId, it.amount, it.direction, it.category,
                    Json.decodeList(it.tags), it.note, it.unit, it.interval, it.nextDate,
                    it.endDate, it.active, it.lastGenerated, it.skipCount,
                )
            },
            reminders = reminders.map {
                V2Reminder(
                    it.id, it.title, it.entryId, it.personId, it.type, it.fireAt,
                    it.timeOfDay, it.repeatDays, it.status, it.snoozedUntil,
                )
            },
            filterPresets = presets.map { V2FilterPreset(it.id, it.name, it.filterJson) },
            attachments = attachments.map {
                V2Attachment(it.id, it.entryId, it.fileName, it.mimeType, it.sizeBytes, it.caption)
            },
        )
        return PRETTY_GSON.toJson(backup)
    }

    // ---- Checks -----------------------------------------------------------

    /** Content fingerprint used to spot the same entry in two files with different ids. */
    fun fingerprint(
        personId: String,
        amount: Long,
        direction: Direction,
        date: Long,
        category: String,
        tags: List<String>,
        note: String,
    ): String {
        val canonical = buildString {
            append(personId).append('|')
            append(amount).append('|')
            append(direction.storage).append('|')
            append(date).append('|')
            append(category.uppercase()).append('|')
            append(tags.joinToString(",") { Text.foldKey(it) }.let { if (it.isEmpty()) "-" else it }).append('|')
            append(Text.oneLine(note).lowercase())
        }
        return sha256Hex(canonical).take(24)
    }

    /** Order-independent digest of the book, so a restore can be verified. */
    fun checksum(people: List<PersonEntity>, entries: List<EntryEntity>): String {
        val rows = buildList {
            people.forEach { add("P|${it.id}|${Text.foldKey(it.name)}") }
            entries.forEach { add("E|${it.id}|${it.personId}|${it.amount}|${it.direction}|${it.date}|${it.category}") }
        }.sorted()
        return sha256Hex(rows.joinToString("\n")).take(32)
    }

    fun verify(parsed: ParsedBackup, expectedChecksum: String?): Boolean {
        if (expectedChecksum.isNullOrBlank()) return true
        return checksum(parsed.people, parsed.entries) == expectedChecksum
    }

    fun sha256Hex(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /** Detects which version a file is without fully parsing it. */
    fun peekVersion(json: String): Int? = try {
        JsonParser.parseString(json).asJsonObject.get("version")?.asInt
    } catch (_: Exception) {
        null
    }

    fun toCompactJson(value: Any): String = COMPACT_GSON.toJson(value)
}

fun EntryEntity.toLedgerEntry(): LedgerEntry = LedgerEntry(
    id = id,
    personId = personId,
    amount = amount,
    direction = Direction.fromStorageOrNull(direction) ?: Direction.GAVE,
    kind = EntryKind.fromStorage(kind),
    category = category,
    tags = Json.decodeList(tags),
    note = note,
    date = date,
    dueDate = dueDate,
    createdAt = createdAt,
    links = Json.decodeList(links),
    splitGroupId = splitGroupId,
    recurringRuleId = recurringRuleId,
)

fun LedgerEntry.toEntity(fingerprint: String = ""): EntryEntity = EntryEntity(
    id = id,
    personId = personId,
    amount = amount,
    direction = direction.storage,
    kind = kind.storage,
    category = category,
    tags = Json.encodeList(tags),
    note = note,
    date = date,
    dueDate = dueDate,
    createdAt = createdAt,
    updatedAt = createdAt,
    links = Json.encodeList(links),
    splitGroupId = splitGroupId,
    recurringRuleId = recurringRuleId,
    fingerprint = fingerprint,
)

/** The same mapping under a name the UI uses for list rows. */
fun LedgerEntry.toEntityRow(): EntryEntity = toEntity()

/** Pretty amount for a preview row. */
fun EntryEntity.previewAmount(): String = Money.toGrouped(amount)
