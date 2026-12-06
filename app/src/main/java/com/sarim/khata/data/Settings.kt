package com.sarim.khata.data

import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Messages
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val storage: String, val label: String) {
    SYSTEM("SYSTEM", "Follow system"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark");

    companion object {
        fun fromStorage(value: String?): ThemeMode =
            entries.firstOrNull { it.storage.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

enum class Density(val storage: String, val label: String) {
    COMFORTABLE("COMFORTABLE", "Comfortable"),
    COMPACT("COMPACT", "Compact");

    companion object {
        fun fromStorage(value: String?): Density =
            entries.firstOrNull { it.storage.equals(value, ignoreCase = true) } ?: COMFORTABLE
    }
}

enum class AutoBackupFrequency(val storage: String, val label: String) {
    OFF("OFF", "Off"),
    DAILY("DAILY", "Daily"),
    WEEKLY("WEEKLY", "Weekly");

    companion object {
        fun fromStorage(value: String?): AutoBackupFrequency =
            entries.firstOrNull { it.storage.equals(value, ignoreCase = true) } ?: OFF
    }
}

enum class NotificationPrivacy(val storage: String, val label: String) {
    FULL("FULL", "Show amounts"),
    HIDE_AMOUNTS("HIDE_AMOUNTS", "Hide amounts"),
    PRIVATE("PRIVATE", "Hide everything on the lock screen");

    companion object {
        fun fromStorage(value: String?): NotificationPrivacy =
            entries.firstOrNull { it.storage.equals(value, ignoreCase = true) } ?: FULL
    }
}

/** Every user preference in one place. Persisted as key/value rows. */
data class AppSettings(
    val currency: String = "PKR",
    val currencySymbol: String = "Rs",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val accentIndex: Int = 0,
    val fontScale: Float = 1.0f,
    val hideAmounts: Boolean = false,
    val highContrast: Boolean = false,
    val reduceMotion: Boolean = false,
    val density: Density = Density.COMFORTABLE,
    val language: String = "en",
    val lockEnabled: Boolean = false,
    val pinHash: String = "",
    val lockTimeoutSeconds: Int = 60,
    val lockOnScreenOff: Boolean = true,
    val biometricEnabled: Boolean = false,
    val autoBackup: AutoBackupFrequency = AutoBackupFrequency.OFF,
    val autoBackupKeep: Int = 7,
    val lastBackupAt: Long = 0L,
    /** The SAF tree the automatic backup writes into. Empty until the user picks one. */
    val autoBackupFolderUri: String = "",
    /** What that folder is called, for the settings row. A uri is unreadable to a person. */
    val autoBackupFolderName: String = "",
    /** When [com.sarim.khata.backup.AutoBackup.runNow] last wrote a file. */
    val lastAutoBackupAt: Long = 0L,
    /** "ok 12 people 155 entries", or the message explaining why it did not happen. */
    val lastAutoBackupResult: String = "",
    val digestEnabled: Boolean = false,
    val digestTime: Int = 9 * 60,
    val weeklyDigestEnabled: Boolean = false,
    val quietHoursStart: Int = 22 * 60,
    val quietHoursEnd: Int = 7 * 60,
    val notificationPrivacy: NotificationPrivacy = NotificationPrivacy.FULL,
    val onboardingDone: Boolean = false,
    val defaultDirection: Direction = Direction.GAVE,
    val showArchivedPeople: Boolean = false,
    val firstDayOfWeek: Int = 1,
    /**
     * True once a real row has been read from the database.
     *
     * The flow starts with a default [AppSettings], which has a blank backup folder and
     * the lock off. Code that acts on settings at startup must wait for this flag, or it
     * acts on the placeholder and silently does nothing.
     */
    val loaded: Boolean = false,
) {
    /** The message language as the domain type. */
    val messageLanguage: Messages.Language get() = Messages.Language.fromCode(language)
}

/**
 * Reads and writes [AppSettings] through the `app_settings` table.
 *
 * Settings live in the database rather than a separate file so that a device
 * transfer or a backup carries them with the book.
 */
class SettingsStore(private val dao: SettingDao) {

    val settings: Flow<AppSettings> = dao.observeAll().map { rows -> fromRows(rows) }

    suspend fun load(): AppSettings = fromRows(dao.all())

    suspend fun update(transform: (AppSettings) -> AppSettings): AppSettings {
        val current = load()
        val next = transform(current)
        write(next)
        return next
    }

    suspend fun write(settings: AppSettings) {
        val now = System.currentTimeMillis()
        settings.toRows().forEach { (key, value) ->
            dao.upsert(SettingEntity(key, value, now))
        }
    }

    suspend fun reset() = dao.deleteAll()

    private fun fromRows(rows: List<SettingEntity>): AppSettings {
        val map = rows.associate { it.key to it.value }
        val defaults = AppSettings()
        fun str(key: String, fallback: String) = map[key] ?: fallback
        fun bool(key: String, fallback: Boolean) = map[key]?.toBooleanStrictOrNull() ?: fallback
        fun int(key: String, fallback: Int) = map[key]?.toIntOrNull() ?: fallback
        fun long(key: String, fallback: Long) = map[key]?.toLongOrNull() ?: fallback
        fun float(key: String, fallback: Float) = map[key]?.toFloatOrNull() ?: fallback
        return AppSettings(loaded = true, 
            currency = str(SettingKeys.CURRENCY, defaults.currency),
            currencySymbol = str(SettingKeys.CURRENCY_SYMBOL, defaults.currencySymbol),
            themeMode = ThemeMode.fromStorage(map[SettingKeys.THEME_MODE]),
            dynamicColor = bool(SettingKeys.DYNAMIC_COLOR, defaults.dynamicColor),
            accentIndex = int(SettingKeys.ACCENT_INDEX, defaults.accentIndex),
            fontScale = float(SettingKeys.FONT_SCALE, defaults.fontScale),
            hideAmounts = bool(SettingKeys.HIDE_AMOUNTS, defaults.hideAmounts),
            highContrast = bool(SettingKeys.HIGH_CONTRAST, defaults.highContrast),
            reduceMotion = bool(SettingKeys.REDUCE_MOTION, defaults.reduceMotion),
            density = Density.fromStorage(map[SettingKeys.DENSITY]),
            language = str(SettingKeys.LANGUAGE, defaults.language),
            lockEnabled = bool(SettingKeys.LOCK_ENABLED, defaults.lockEnabled),
            pinHash = str(SettingKeys.PIN_HASH, defaults.pinHash),
            lockTimeoutSeconds = int(SettingKeys.LOCK_TIMEOUT, defaults.lockTimeoutSeconds),
            lockOnScreenOff = bool(SettingKeys.LOCK_ON_SCREEN_OFF, defaults.lockOnScreenOff),
            biometricEnabled = bool(SettingKeys.BIOMETRIC, defaults.biometricEnabled),
            autoBackup = AutoBackupFrequency.fromStorage(map[SettingKeys.AUTO_BACKUP]),
            autoBackupKeep = int(SettingKeys.AUTO_BACKUP_KEEP, defaults.autoBackupKeep),
            lastBackupAt = long(SettingKeys.LAST_BACKUP_AT, defaults.lastBackupAt),
            autoBackupFolderUri = str(SettingKeys.AUTO_BACKUP_FOLDER_URI, defaults.autoBackupFolderUri),
            autoBackupFolderName = str(SettingKeys.AUTO_BACKUP_FOLDER_NAME, defaults.autoBackupFolderName),
            lastAutoBackupAt = long(SettingKeys.LAST_AUTO_BACKUP_AT, defaults.lastAutoBackupAt),
            lastAutoBackupResult = str(SettingKeys.LAST_AUTO_BACKUP_RESULT, defaults.lastAutoBackupResult),
            digestEnabled = bool(SettingKeys.DIGEST_ENABLED, defaults.digestEnabled),
            digestTime = int(SettingKeys.DIGEST_TIME, defaults.digestTime),
            weeklyDigestEnabled = bool(SettingKeys.WEEKLY_DIGEST, defaults.weeklyDigestEnabled),
            quietHoursStart = int(SettingKeys.QUIET_START, defaults.quietHoursStart),
            quietHoursEnd = int(SettingKeys.QUIET_END, defaults.quietHoursEnd),
            notificationPrivacy = NotificationPrivacy.fromStorage(map[SettingKeys.NOTIFICATION_PRIVACY]),
            onboardingDone = bool(SettingKeys.ONBOARDING_DONE, defaults.onboardingDone),
            defaultDirection = Direction.fromStorageOrNull(map[SettingKeys.DEFAULT_DIRECTION]) ?: defaults.defaultDirection,
            showArchivedPeople = bool(SettingKeys.SHOW_ARCHIVED, defaults.showArchivedPeople),
            firstDayOfWeek = int(SettingKeys.FIRST_DAY_OF_WEEK, defaults.firstDayOfWeek),
        )
    }

    private fun AppSettings.toRows(): List<Pair<String, String>> = listOf(
        SettingKeys.CURRENCY to currency,
        SettingKeys.CURRENCY_SYMBOL to currencySymbol,
        SettingKeys.THEME_MODE to themeMode.storage,
        SettingKeys.DYNAMIC_COLOR to dynamicColor.toString(),
        SettingKeys.ACCENT_INDEX to accentIndex.toString(),
        SettingKeys.FONT_SCALE to fontScale.toString(),
        SettingKeys.HIDE_AMOUNTS to hideAmounts.toString(),
        SettingKeys.HIGH_CONTRAST to highContrast.toString(),
        SettingKeys.REDUCE_MOTION to reduceMotion.toString(),
        SettingKeys.DENSITY to density.storage,
        SettingKeys.LANGUAGE to language,
        SettingKeys.LOCK_ENABLED to lockEnabled.toString(),
        SettingKeys.PIN_HASH to pinHash,
        SettingKeys.LOCK_TIMEOUT to lockTimeoutSeconds.toString(),
        SettingKeys.LOCK_ON_SCREEN_OFF to lockOnScreenOff.toString(),
        SettingKeys.BIOMETRIC to biometricEnabled.toString(),
        SettingKeys.AUTO_BACKUP to autoBackup.storage,
        SettingKeys.AUTO_BACKUP_KEEP to autoBackupKeep.toString(),
        SettingKeys.LAST_BACKUP_AT to lastBackupAt.toString(),
        SettingKeys.AUTO_BACKUP_FOLDER_URI to autoBackupFolderUri,
        SettingKeys.AUTO_BACKUP_FOLDER_NAME to autoBackupFolderName,
        SettingKeys.LAST_AUTO_BACKUP_AT to lastAutoBackupAt.toString(),
        SettingKeys.LAST_AUTO_BACKUP_RESULT to lastAutoBackupResult,
        SettingKeys.DIGEST_ENABLED to digestEnabled.toString(),
        SettingKeys.DIGEST_TIME to digestTime.toString(),
        SettingKeys.WEEKLY_DIGEST to weeklyDigestEnabled.toString(),
        SettingKeys.QUIET_START to quietHoursStart.toString(),
        SettingKeys.QUIET_END to quietHoursEnd.toString(),
        SettingKeys.NOTIFICATION_PRIVACY to notificationPrivacy.storage,
        SettingKeys.ONBOARDING_DONE to onboardingDone.toString(),
        SettingKeys.DEFAULT_DIRECTION to defaultDirection.storage,
        SettingKeys.SHOW_ARCHIVED to showArchivedPeople.toString(),
        SettingKeys.FIRST_DAY_OF_WEEK to firstDayOfWeek.toString(),
    )
}

private object SettingKeys {
    const val CURRENCY = "currency"
    const val CURRENCY_SYMBOL = "currencySymbol"
    const val THEME_MODE = "themeMode"
    const val DYNAMIC_COLOR = "dynamicColor"
    const val ACCENT_INDEX = "accentIndex"
    const val FONT_SCALE = "fontScale"
    const val HIDE_AMOUNTS = "hideAmounts"
    const val HIGH_CONTRAST = "highContrast"
    const val REDUCE_MOTION = "reduceMotion"
    const val DENSITY = "density"
    const val LANGUAGE = "language"
    const val LOCK_ENABLED = "lockEnabled"
    const val PIN_HASH = "pinHash"
    const val LOCK_TIMEOUT = "lockTimeoutSeconds"
    const val LOCK_ON_SCREEN_OFF = "lockOnScreenOff"
    const val BIOMETRIC = "biometricEnabled"
    const val AUTO_BACKUP = "autoBackup"
    const val AUTO_BACKUP_KEEP = "autoBackupKeep"
    const val LAST_BACKUP_AT = "lastBackupAt"
    const val AUTO_BACKUP_FOLDER_URI = "autoBackupFolderUri"
    const val AUTO_BACKUP_FOLDER_NAME = "autoBackupFolderName"
    const val LAST_AUTO_BACKUP_AT = "lastAutoBackupAt"
    const val LAST_AUTO_BACKUP_RESULT = "lastAutoBackupResult"
    const val DIGEST_ENABLED = "digestEnabled"
    const val DIGEST_TIME = "digestTime"
    const val WEEKLY_DIGEST = "weeklyDigestEnabled"
    const val QUIET_START = "quietHoursStart"
    const val QUIET_END = "quietHoursEnd"
    const val NOTIFICATION_PRIVACY = "notificationPrivacy"
    const val ONBOARDING_DONE = "onboardingDone"
    const val DEFAULT_DIRECTION = "defaultDirection"
    const val SHOW_ARCHIVED = "showArchivedPeople"
    const val FIRST_DAY_OF_WEEK = "firstDayOfWeek"
}

/** Lets tests and previews pin the clock. */
interface Clock {
    fun nowMillis(): Long
    fun todayEpochDay(): Long
}

object SystemClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun todayEpochDay(): Long = DateUtil.todayEpochDay()
}

