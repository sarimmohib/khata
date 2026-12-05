package com.sarim.khata.backup

import com.google.gson.annotations.SerializedName

/**
 * The v1 backup format, exactly as `khata-backup-2026-12-05.json` is written.
 *
 * Field names and types match the file byte for byte, so the same data classes are
 * used for reading a v1 file and writing one back out. Unknown fields are ignored
 * by Gson, which is what lets a v2 file be read by a v1-aware build.
 */
data class V1Backup(
    @SerializedName("version") val version: Int = 1,
    @SerializedName("settings") val settings: V1Settings? = null,
    @SerializedName("people") val people: List<V1Person> = emptyList(),
    @SerializedName("entries") val entries: List<V1Entry> = emptyList(),
)

data class V1Settings(
    @SerializedName("currency") val currency: String? = null,
    @SerializedName("themeMode") val themeMode: String? = null,
    @SerializedName("dynamicColor") val dynamicColor: Boolean? = null,
)

data class V1Person(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("note") val note: String? = null,
    @SerializedName("colorIndex") val colorIndex: Int? = null,
    @SerializedName("createdAt") val createdAt: Long? = null,
)

data class V1Entry(
    @SerializedName("id") val id: String = "",
    @SerializedName("personId") val personId: String = "",
    /** Minor units: `16000` is Rs 160.00. */
    @SerializedName("amount") val amount: Long = 0L,
    /** `LENT` (I gave) or `BORROWED` (I took). */
    @SerializedName("direction") val direction: String = "",
    @SerializedName("category") val category: String? = null,
    @SerializedName("tags") val tags: List<String>? = null,
    @SerializedName("note") val note: String? = null,
    /** Epoch day: `20708` is 2026-09-12. */
    @SerializedName("date") val date: Long = 0L,
    @SerializedName("dueDate") val dueDate: Long? = null,
    /** v1 stored repayments here; on import each becomes an opposite-direction entry. */
    @SerializedName("payments") val payments: List<V1Payment>? = null,
    @SerializedName("createdAt") val createdAt: Long? = null,
)

data class V1Payment(
    @SerializedName("id") val id: String = "",
    @SerializedName("amount") val amount: Long = 0L,
    @SerializedName("date") val date: Long = 0L,
    @SerializedName("note") val note: String? = null,
)

/**
 * The v2 format: v1 plus the fields this app adds. `version` is 2, `entries` gain
 * `kind` and `links`, and the conversion of v1 payments is recorded in
 * `meta.convertedPayments` so a round trip is auditable.
 */
data class V2Backup(
    @SerializedName("version") val version: Int = 2,
    @SerializedName("app") val app: String = "khata",
    @SerializedName("exportedAt") val exportedAt: Long = 0L,
    @SerializedName("meta") val meta: V2Meta? = null,
    @SerializedName("settings") val settings: V2Settings? = null,
    @SerializedName("people") val people: List<V2Person> = emptyList(),
    @SerializedName("entries") val entries: List<V2Entry> = emptyList(),
    @SerializedName("categories") val categories: List<V2Category> = emptyList(),
    @SerializedName("templates") val templates: List<V2Template> = emptyList(),
    @SerializedName("recurring") val recurring: List<V2Recurring> = emptyList(),
    @SerializedName("reminders") val reminders: List<V2Reminder> = emptyList(),
    @SerializedName("filterPresets") val filterPresets: List<V2FilterPreset> = emptyList(),
    @SerializedName("attachments") val attachments: List<V2Attachment> = emptyList(),
)

data class V2Meta(
    @SerializedName("counts") val counts: Map<String, Int> = emptyMap(),
    @SerializedName("netBalance") val netBalance: Long = 0L,
    @SerializedName("checksum") val checksum: String = "",
    @SerializedName("convertedPayments") val convertedPayments: Int = 0,
    @SerializedName("note") val note: String = "",
)

data class V2Settings(
    @SerializedName("currency") val currency: String? = null,
    @SerializedName("themeMode") val themeMode: String? = null,
    @SerializedName("dynamicColor") val dynamicColor: Boolean? = null,
    @SerializedName("accentIndex") val accentIndex: Int? = null,
    @SerializedName("fontScale") val fontScale: Float? = null,
    @SerializedName("hideAmounts") val hideAmounts: Boolean? = null,
    @SerializedName("highContrast") val highContrast: Boolean? = null,
    @SerializedName("reduceMotion") val reduceMotion: Boolean? = null,
    @SerializedName("density") val density: String? = null,
    @SerializedName("language") val language: String? = null,
    @SerializedName("lockEnabled") val lockEnabled: Boolean? = null,
    @SerializedName("lockTimeoutSeconds") val lockTimeoutSeconds: Int? = null,
    @SerializedName("biometricEnabled") val biometricEnabled: Boolean? = null,
    @SerializedName("autoBackup") val autoBackup: String? = null,
    @SerializedName("autoBackupKeep") val autoBackupKeep: Int? = null,
    @SerializedName("digestEnabled") val digestEnabled: Boolean? = null,
    @SerializedName("digestTime") val digestTime: Int? = null,
    @SerializedName("quietHoursStart") val quietHoursStart: Int? = null,
    @SerializedName("quietHoursEnd") val quietHoursEnd: Int? = null,
    @SerializedName("notificationPrivacy") val notificationPrivacy: String? = null,
    @SerializedName("onboardingDone") val onboardingDone: Boolean? = null,
)

data class V2Person(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("note") val note: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("colorIndex") val colorIndex: Int? = null,
    @SerializedName("createdAt") val createdAt: Long? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null,
    @SerializedName("archived") val archived: Boolean? = null,
    @SerializedName("favorite") val favorite: Boolean? = null,
    @SerializedName("pinnedNote") val pinnedNote: String? = null,
    @SerializedName("defaultCategory") val defaultCategory: String? = null,
    @SerializedName("defaultTags") val defaultTags: List<String>? = null,
    @SerializedName("defaultDirection") val defaultDirection: String? = null,
    @SerializedName("messageLanguage") val messageLanguage: String? = null,
    @SerializedName("isPrivate") val isPrivate: Boolean? = null,
    @SerializedName("contactLookupKey") val contactLookupKey: String? = null,
)

data class V2Entry(
    @SerializedName("id") val id: String = "",
    @SerializedName("personId") val personId: String = "",
    @SerializedName("amount") val amount: Long = 0L,
    @SerializedName("direction") val direction: String = "",
    @SerializedName("kind") val kind: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("tags") val tags: List<String>? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("date") val date: Long = 0L,
    @SerializedName("dueDate") val dueDate: Long? = null,
    @SerializedName("createdAt") val createdAt: Long? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null,
    @SerializedName("links") val links: List<String>? = null,
    @SerializedName("splitGroupId") val splitGroupId: String? = null,
    @SerializedName("recurringRuleId") val recurringRuleId: String? = null,
    @SerializedName("fingerprint") val fingerprint: String? = null,
)

data class V2Category(
    @SerializedName("id") val id: String = "",
    @SerializedName("key") val key: String = "",
    @SerializedName("displayName") val displayName: String = "",
    @SerializedName("icon") val icon: String? = null,
    /** The angle on the colour wheel, so a restore keeps the category's colour. */
    @SerializedName("hueDegrees") val hueDegrees: Float? = null,
    @SerializedName("sortOrder") val sortOrder: Int? = null,
)

data class V2Template(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("personId") val personId: String? = null,
    @SerializedName("amount") val amount: Long? = null,
    @SerializedName("direction") val direction: String = "GAVE",
    @SerializedName("category") val category: String? = null,
    @SerializedName("tags") val tags: List<String>? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("useCount") val useCount: Int? = null,
)

data class V2Recurring(
    @SerializedName("id") val id: String = "",
    @SerializedName("personId") val personId: String = "",
    @SerializedName("amount") val amount: Long = 0L,
    @SerializedName("direction") val direction: String = "GAVE",
    @SerializedName("category") val category: String? = null,
    @SerializedName("tags") val tags: List<String>? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("unit") val unit: String = "MONTHLY",
    @SerializedName("interval") val interval: Int = 1,
    @SerializedName("nextDate") val nextDate: Long = 0L,
    @SerializedName("endDate") val endDate: Long? = null,
    @SerializedName("active") val active: Boolean = true,
    @SerializedName("lastGenerated") val lastGenerated: Long? = null,
    @SerializedName("skipCount") val skipCount: Int = 0,
)

data class V2Reminder(
    @SerializedName("id") val id: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("entryId") val entryId: String? = null,
    @SerializedName("personId") val personId: String? = null,
    @SerializedName("type") val type: String = "ENTRY",
    @SerializedName("fireAt") val fireAt: Long = 0L,
    @SerializedName("timeOfDay") val timeOfDay: Int? = null,
    @SerializedName("repeatDays") val repeatDays: Int = 0,
    @SerializedName("status") val status: String = "PENDING",
    @SerializedName("snoozedUntil") val snoozedUntil: Long? = null,
)

data class V2FilterPreset(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("filterJson") val filterJson: String = "",
)

data class V2Attachment(
    @SerializedName("id") val id: String = "",
    @SerializedName("entryId") val entryId: String = "",
    @SerializedName("fileName") val fileName: String = "",
    @SerializedName("mimeType") val mimeType: String = "",
    @SerializedName("sizeBytes") val sizeBytes: Long = 0L,
    @SerializedName("caption") val caption: String? = null,
)
