package com.sarim.khata.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One person in the book.
 *
 * `id` is the UUID from the v1 backup, kept verbatim so that a file written by the
 * old app and a file written here describe the same rows.
 */
@Entity(
    tableName = "people",
    indices = [Index("name"), Index("archived"), Index("createdAt")],
)
data class PersonEntity(
    @PrimaryKey val id: String,
    val name: String,
    val note: String = "",
    val phone: String = "",
    val colorIndex: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val archived: Boolean = false,
    val favorite: Boolean = false,
    val pinnedNote: String = "",
    val defaultCategory: String? = null,
    val defaultTags: String = "[]",
    val defaultDirection: String? = null,
    val messageLanguage: String = "en",
    val isPrivate: Boolean = false,
    val contactLookupKey: String? = null,
    val deletedAt: Long? = null,
)

/**
 * One movement of money — or one note.
 *
 * There is deliberately no "paid" column. A repayment is a new row with the
 * opposite direction, so the balance is always `SUM(GAVE) - SUM(TOOK)`.
 *
 * `date` is an epoch day, exactly as the v1 backup stores it. `createdAt` is
 * epoch millis and is only used for ordering entries that share a date.
 */
@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("personId"),
        Index("date"),
        Index("direction"),
        Index("category"),
        Index("kind"),
        Index("dueDate"),
        Index("deletedAt"),
        Index("splitGroupId"),
        Index("recurringRuleId"),
    ],
)
data class EntryEntity(
    @PrimaryKey val id: String,
    val personId: String,
    /** Minor units (paisa). Zero for a pure note. */
    val amount: Long,
    /** `GAVE` or `TOOK`. */
    val direction: String,
    /** `NORMAL`, `SETTLEMENT`, `SPLIT`, `RECURRING`, `NOTE`. */
    val kind: String = "NORMAL",
    val category: String = "OTHER",
    /** JSON array of strings. */
    val tags: String = "[]",
    val note: String = "",
    /** Epoch day. */
    val date: Long,
    /** Epoch day, or null. */
    val dueDate: Long? = null,
    /** Epoch millis. */
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    /** JSON array of entry ids this entry settles. */
    val links: String = "[]",
    val splitGroupId: String? = null,
    val recurringRuleId: String? = null,
    val fingerprint: String = "",
    val deletedAt: Long? = null,
)

/**
 * A thing rather than money: a tool, a book, a charger.
 *
 * Stuff is tracked separately from the ledger because it comes back as itself, not
 * as a repayment, and "who has my drill" should never move a balance.
 *
 * - [LENT] means they have my thing and owe it back.
 * - [BORROWED] means I have theirs and owe it back.
 *
 * A thing is returned by setting [returnedAt], never deleted, so the history of who
 * borrowed what stays readable.
 */
@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("personId"), Index("state"), Index("dueDate"), Index("returnedAt")],
)
data class ItemEntity(
    @PrimaryKey val id: String,
    val personId: String,
    val name: String,
    val description: String = "",
    /** `LENT` (they have mine) or `BORROWED` (I have theirs). */
    val state: String = "LENT",
    /** Free text: "good condition", "needs a new blade". */
    val condition: String = "",
    /** What it is worth, in minor units. Optional; never touches a balance. */
    val estimatedValue: Long = 0L,
    val quantity: Int = 1,
    val lentDate: Long,
    val dueDate: Long? = null,
    val returnedAt: Long? = null,
    val note: String = "",
    val tags: String = "[]",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
)

/** A photo or file stored next to an entry. The bytes live on disk, not here. */
@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = EntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("entryId")],
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val entryId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val caption: String = "",
)

/** A user-defined category. Built-ins are not stored here. */
@Entity(tableName = "categories", indices = [Index(value = ["key"], unique = true)])
data class CategoryEntity(
    @PrimaryKey val id: String,
    val key: String,
    val displayName: String,
    val icon: String = "category",
    /** The angle on the colour wheel, so the palette can generate every tone. */
    val hueDegrees: Float = 176f,
    val sortOrder: Int = 100,
    val createdAt: Long = 0L,
)

enum class ReminderStatus(val storage: String) {
    PENDING("PENDING"),
    FIRED("FIRED"),
    DONE("DONE"),
    SNOOZED("SNOOZED");

    companion object {
        fun fromStorage(value: String?): ReminderStatus =
            entries.firstOrNull { it.storage == value } ?: PENDING
    }
}

/** A reminder for an entry, a person, or a digest. */
@Entity(
    tableName = "reminders",
    indices = [Index("entryId"), Index("personId"), Index("fireAt"), Index("status")],
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val entryId: String? = null,
    val personId: String? = null,
    /** `ENTRY`, `PERSON`, `DIGEST_DAILY`, `DIGEST_WEEKLY`, `INACTIVITY`. */
    val type: String = "ENTRY",
    /** Epoch millis. */
    val fireAt: Long,
    /** Minutes from midnight, for repeating reminders. */
    val timeOfDay: Int? = null,
    val repeatDays: Int = 0,
    val status: String = "PENDING",
    val snoozedUntil: Long? = null,
    val createdAt: Long = 0L,
    val firedAt: Long? = null,
)

/** A rule that posts the same entry again. */
@Entity(
    tableName = "recurring_rules",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("personId"), Index("nextDate"), Index("active")],
)
data class RecurringRuleEntity(
    @PrimaryKey val id: String,
    val personId: String,
    val amount: Long,
    val direction: String,
    val category: String = "OTHER",
    val tags: String = "[]",
    val note: String = "",
    /** `DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY`. */
    val unit: String = "MONTHLY",
    val interval: Int = 1,
    /** Epoch day. */
    val nextDate: Long,
    val endDate: Long? = null,
    val active: Boolean = true,
    val lastGenerated: Long? = null,
    val createdAt: Long = 0L,
    /** How many occurrences to skip, consumed by the "skip next" action. */
    val skipCount: Int = 0,
)

/** A reusable entry shape. */
@Entity(tableName = "templates", indices = [Index("name")])
data class TemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val personId: String? = null,
    /** Null means "ask me when applied". */
    val amount: Long? = null,
    val direction: String = "GAVE",
    val category: String = "OTHER",
    val tags: String = "[]",
    val note: String = "",
    val createdAt: Long = 0L,
    val useCount: Int = 0,
)

/** Who changed what, when. Kept small and never pruned while the book is small. */
@Entity(tableName = "audit_log", indices = [Index("createdAt"), Index("entityType"), Index("entityId")])
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val action: String,
    val entityType: String,
    val entityId: String,
    val summary: String,
    val beforeJson: String? = null,
    val afterJson: String? = null,
    val createdAt: Long = 0L,
)

/** A saved ledger filter. */
@Entity(tableName = "filter_presets", indices = [Index("name")])
data class FilterPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val filterJson: String,
    val createdAt: Long = 0L,
)

/** Key/value settings that are not worth a typed column each. */
@Entity(tableName = "app_settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = 0L,
)
