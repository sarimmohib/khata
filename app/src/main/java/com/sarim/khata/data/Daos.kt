package com.sarim.khata.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Per-person totals computed in SQL. `net` is positive when they owe me. */
data class PersonBalanceRow(
    val personId: String,
    val gave: Long,
    val took: Long,
    val entryCount: Int,
    val firstDate: Long?,
    val lastDate: Long?,
    val overdueCount: Int,
) {
    val net: Long get() = gave - took
}

/** A person joined with their totals, which is what the home list renders. */
data class PersonWithBalance(
    @androidx.room.Embedded val person: PersonEntity,
    val gave: Long,
    val took: Long,
    val entryCount: Int,
    val firstDate: Long?,
    val lastDate: Long?,
    val overdueCount: Int,
) {
    val net: Long get() = gave - took
}

data class CategoryTotal(
    val category: String,
    val direction: String,
    val total: Long,
    val count: Int,
)

data class TagTotal(
    val tag: String,
    val direction: String,
    val total: Long,
    val count: Int,
)

data class MonthlyTotal(
    val yearMonth: String,
    val direction: String,
    val total: Long,
    val count: Int,
)

data class DayTotal(
    val date: Long,
    val direction: String,
    val total: Long,
    val count: Int,
)

@Dao
interface PersonDao {

    @Query("SELECT * FROM people WHERE deletedAt IS NULL AND archived = 0 ORDER BY favorite DESC, name COLLATE NOCASE")
    fun observeActive(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE deletedAt IS NULL ORDER BY favorite DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeleted(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE deletedAt IS NULL AND archived = 1 ORDER BY name COLLATE NOCASE")
    fun observeArchived(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun byId(id: String): PersonEntity?

    @Query("SELECT * FROM people WHERE id = :id")
    fun observeById(id: String): Flow<PersonEntity?>

    @Query("SELECT * FROM people")
    suspend fun allIncludingDeleted(): List<PersonEntity>

    @Query("SELECT * FROM people WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrashed(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE deletedAt IS NULL")
    suspend fun allActive(): List<PersonEntity>

    @Query("SELECT * FROM people WHERE deletedAt IS NULL AND archived = 0")
    suspend fun allVisible(): List<PersonEntity>

    @Query("SELECT COUNT(*) FROM people WHERE deletedAt IS NULL AND archived = 0")
    suspend fun countVisible(): Int

    @Query("SELECT * FROM people WHERE deletedAt IS NULL AND lower(name) = lower(:name) LIMIT 1")
    suspend fun byName(name: String): PersonEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(person: PersonEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(people: List<PersonEntity>): List<Long>

    @Update
    suspend fun update(person: PersonEntity)

    @Delete
    suspend fun hardDelete(person: PersonEntity)

    @Query("UPDATE people SET deletedAt = :at WHERE id = :id")
    suspend fun softDelete(id: String, at: Long)

    @Query("UPDATE people SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: String)

    @Query("DELETE FROM people WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("UPDATE people SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean)

    @Query("UPDATE people SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE people SET name = :name, note = :note, phone = :phone, colorIndex = :colorIndex, updatedAt = :at WHERE id = :id")
    suspend fun updateProfile(id: String, name: String, note: String, phone: String, colorIndex: Int, at: Long)

    @Query("UPDATE people SET pinnedNote = :note, updatedAt = :at WHERE id = :id")
    suspend fun setPinnedNote(id: String, note: String, at: Long)

    @Query("UPDATE people SET defaultCategory = :category, defaultTags = :tags, defaultDirection = :direction WHERE id = :id")
    suspend fun setDefaults(id: String, category: String?, tags: String, direction: String?)

    @Query("UPDATE people SET messageLanguage = :language WHERE id = :id")
    suspend fun setMessageLanguage(id: String, language: String)

    @Query("UPDATE people SET isPrivate = :isPrivate WHERE id = :id")
    suspend fun setPrivate(id: String, isPrivate: Boolean)

    @Query("DELETE FROM people")
    suspend fun deleteAll()
}

@Dao
interface EntryDao {

    @Query("SELECT * FROM entries WHERE deletedAt IS NULL AND personId = :personId ORDER BY date DESC, createdAt DESC")
    fun observeForPerson(personId: String): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE deletedAt IS NULL ORDER BY date DESC, createdAt DESC")
    fun observeAll(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeleted(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE deletedAt IS NULL AND personId = :personId ORDER BY date ASC, createdAt ASC")
    suspend fun forPerson(personId: String): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE deletedAt IS NULL ORDER BY date ASC, createdAt ASC")
    suspend fun all(): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE personId = :personId ORDER BY date ASC, createdAt ASC")
    suspend fun forPersonIncludingDeleted(personId: String): List<EntryEntity>

    @Query("SELECT * FROM entries ORDER BY date ASC, createdAt ASC")
    suspend fun allIncludingDeleted(): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE deletedAt IS NOT NULL")
    suspend fun allDeleted(): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun byId(id: String): EntryEntity?

    @Query("SELECT * FROM entries WHERE id = :id")
    fun observeById(id: String): Flow<EntryEntity?>

    @Query("SELECT * FROM entries WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<EntryEntity>

    @Query("SELECT COUNT(*) FROM entries WHERE deletedAt IS NULL")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM entries WHERE deletedAt IS NULL AND personId = :personId")
    suspend fun countForPerson(personId: String): Int

    @Query("SELECT DISTINCT tags FROM entries WHERE deletedAt IS NULL AND tags != '[]'")
    suspend fun distinctTagBlobs(): List<String>

    @Query("SELECT * FROM entries WHERE deletedAt IS NULL AND dueDate IS NOT NULL AND dueDate < :today")
    suspend fun overdue(today: Long): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE deletedAt IS NULL AND fingerprint = :fingerprint LIMIT 1")
    suspend fun byFingerprint(fingerprint: String): EntryEntity?

    @Query("SELECT fingerprint FROM entries WHERE fingerprint != ''")
    suspend fun allFingerprints(): List<String>

    @Query("SELECT id FROM entries WHERE deletedAt IS NULL AND id IN (:ids)")
    suspend fun existingIds(ids: List<String>): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: EntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entries: List<EntryEntity>): List<Long>

    @Query("SELECT * FROM entries WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrashed(): Flow<List<EntryEntity>>

    @Update
    suspend fun update(entry: EntryEntity)

    @Delete
    suspend fun hardDelete(entry: EntryEntity)

    @Query("UPDATE entries SET deletedAt = :at WHERE id = :id")
    suspend fun softDelete(id: String, at: Long)

    @Query("UPDATE entries SET deletedAt = :at WHERE id IN (:ids)")
    suspend fun softDeleteAll(ids: List<String>, at: Long)

    @Query("UPDATE entries SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: String)

    @Query("UPDATE entries SET deletedAt = NULL WHERE id IN (:ids)")
    suspend fun restoreAll(ids: List<String>)

    @Query("UPDATE entries SET category = :category, updatedAt = :at WHERE id IN (:ids)")
    suspend fun bulkSetCategory(ids: List<String>, category: String, at: Long)

    @Query("UPDATE entries SET date = :date, updatedAt = :at WHERE id IN (:ids)")
    suspend fun bulkSetDate(ids: List<String>, date: Long, at: Long)

    @Query("UPDATE entries SET personId = :personId, updatedAt = :at WHERE id IN (:ids)")
    suspend fun bulkMove(ids: List<String>, personId: String, at: Long)

    @Query("DELETE FROM entries WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM entries")
    suspend fun deleteAll()

    // ---- Aggregates -------------------------------------------------------

    @Query(
        """
        SELECT personId,
               SUM(CASE WHEN direction = 'GAVE' THEN amount ELSE 0 END) AS gave,
               SUM(CASE WHEN direction = 'TOOK' THEN amount ELSE 0 END) AS took,
               COUNT(*) AS entryCount,
               MIN(date) AS firstDate,
               MAX(date) AS lastDate,
               SUM(CASE WHEN dueDate IS NOT NULL AND dueDate < :today THEN 1 ELSE 0 END) AS overdueCount
        FROM entries
        WHERE deletedAt IS NULL AND kind != 'NOTE'
        GROUP BY personId
        """
    )
    fun observeBalances(today: Long): Flow<List<PersonBalanceRow>>

    @Query(
        """
        SELECT personId,
               SUM(CASE WHEN direction = 'GAVE' THEN amount ELSE 0 END) AS gave,
               SUM(CASE WHEN direction = 'TOOK' THEN amount ELSE 0 END) AS took,
               COUNT(*) AS entryCount,
               MIN(date) AS firstDate,
               MAX(date) AS lastDate,
               SUM(CASE WHEN dueDate IS NOT NULL AND dueDate < :today THEN 1 ELSE 0 END) AS overdueCount
        FROM entries
        WHERE deletedAt IS NULL AND kind != 'NOTE'
        GROUP BY personId
        """
    )
    suspend fun balances(today: Long): List<PersonBalanceRow>

    @Query(
        """
        SELECT p.*,
               COALESCE(b.gave, 0) AS gave,
               COALESCE(b.took, 0) AS took,
               COALESCE(b.entryCount, 0) AS entryCount,
               b.firstDate AS firstDate,
               b.lastDate AS lastDate,
               COALESCE(b.overdueCount, 0) AS overdueCount
        FROM people p
        LEFT JOIN (
            SELECT personId,
                   SUM(CASE WHEN direction = 'GAVE' THEN amount ELSE 0 END) AS gave,
                   SUM(CASE WHEN direction = 'TOOK' THEN amount ELSE 0 END) AS took,
                   COUNT(*) AS entryCount,
                   MIN(date) AS firstDate,
                   MAX(date) AS lastDate,
                   SUM(CASE WHEN dueDate IS NOT NULL AND dueDate < :today THEN 1 ELSE 0 END) AS overdueCount
            FROM entries
            WHERE deletedAt IS NULL AND kind != 'NOTE'
            GROUP BY personId
        ) b ON b.personId = p.id
        WHERE p.deletedAt IS NULL AND p.archived = 0
        ORDER BY p.favorite DESC, p.name COLLATE NOCASE
        """
    )
    fun observePeopleWithBalances(today: Long): Flow<List<PersonWithBalance>>

    @Query(
        """
        SELECT category, direction, SUM(amount) AS total, COUNT(*) AS count
        FROM entries
        WHERE deletedAt IS NULL AND kind != 'NOTE'
          AND (:from IS NULL OR date >= :from) AND (:to IS NULL OR date <= :to)
        GROUP BY category, direction
        """
    )
    suspend fun categoryTotals(from: Long?, to: Long?): List<CategoryTotal>

    @Query(
        """
        SELECT direction, SUM(amount) AS total, COUNT(*) AS count
        FROM entries
        WHERE deletedAt IS NULL AND kind != 'NOTE'
          AND (:from IS NULL OR date >= :from) AND (:to IS NULL OR date <= :to)
        GROUP BY direction
        """
    )
    suspend fun directionTotals(from: Long?, to: Long?): List<DirectionTotal>

    @Query(
        """
        SELECT date, direction, SUM(amount) AS total, COUNT(*) AS count
        FROM entries
        WHERE deletedAt IS NULL AND kind != 'NOTE'
          AND (:from IS NULL OR date >= :from) AND (:to IS NULL OR date <= :to)
        GROUP BY date, direction
        ORDER BY date ASC
        """
    )
    suspend fun dayTotals(from: Long?, to: Long?): List<DayTotal>

    @Query("SELECT * FROM entries WHERE deletedAt IS NULL AND splitGroupId = :groupId")
    suspend fun splitGroup(groupId: String): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE deletedAt IS NULL AND recurringRuleId = :ruleId ORDER BY date ASC")
    suspend fun generatedBy(ruleId: String): List<EntryEntity>
}

data class DirectionTotal(
    val direction: String,
    val total: Long,
    val count: Int,
)

@Dao
interface ItemDao {

    @Query("SELECT * FROM items WHERE deletedAt IS NULL ORDER BY returnedAt IS NULL DESC, lentDate DESC")
    fun observeAll(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE deletedAt IS NULL AND personId = :personId ORDER BY lentDate DESC")
    fun observeForPerson(personId: String): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE deletedAt IS NULL AND returnedAt IS NULL ORDER BY lentDate DESC")
    fun observeOutstanding(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE deletedAt IS NULL AND returnedAt IS NOT NULL ORDER BY returnedAt DESC")
    fun observeReturned(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE deletedAt IS NULL")
    suspend fun all(): List<ItemEntity>

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun byId(id: String): ItemEntity?

    @Query("SELECT * FROM items WHERE deletedAt IS NULL AND personId = :personId")
    suspend fun forPerson(personId: String): List<ItemEntity>

    @Query("SELECT COUNT(*) FROM items WHERE deletedAt IS NULL AND returnedAt IS NULL")
    suspend fun countOutstanding(): Int

    @Query("SELECT COUNT(*) FROM items WHERE deletedAt IS NULL AND returnedAt IS NULL AND state = :state")
    suspend fun countOutstandingByState(state: String): Int

    @Query("SELECT DISTINCT tags FROM items WHERE deletedAt IS NULL AND tags != '[]'")
    suspend fun distinctTagBlobs(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: ItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<ItemEntity>): List<Long>

    @Update
    suspend fun update(item: ItemEntity)

    @Query("UPDATE items SET returnedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun markReturned(id: String, at: Long)

    @Query("UPDATE items SET returnedAt = NULL, updatedAt = :at WHERE id = :id")
    suspend fun markNotReturned(id: String, at: Long)

    @Query("UPDATE items SET deletedAt = :at WHERE id = :id")
    suspend fun softDelete(id: String, at: Long)

    @Query("UPDATE items SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: String)

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM items")
    suspend fun deleteAll()
}

@Dao
interface AttachmentDao {

    @Query("SELECT * FROM attachments WHERE entryId = :entryId ORDER BY createdAt ASC")
    fun observeForEntry(entryId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE entryId = :entryId ORDER BY createdAt ASC")
    suspend fun forEntry(entryId: String): List<AttachmentEntity>

    @Query("SELECT * FROM attachments")
    suspend fun all(): List<AttachmentEntity>

    @Query("SELECT DISTINCT entryId FROM attachments")
    suspend fun entryIdsWithAttachments(): List<String>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM attachments")
    suspend fun totalBytes(): Long

    @Query("SELECT COUNT(*) FROM attachments")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attachment: AttachmentEntity)

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM attachments WHERE entryId = :entryId")
    suspend fun deleteForEntry(entryId: String)

    @Query("DELETE FROM attachments")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, displayName COLLATE NOCASE")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, displayName COLLATE NOCASE")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE `key` = :key LIMIT 1")
    suspend fun byKey(key: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM categories WHERE `key` = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders ORDER BY fireAt ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE status = 'PENDING' OR status = 'SNOOZED' ORDER BY fireAt ASC")
    suspend fun active(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE status IN ('PENDING','SNOOZED') AND fireAt <= :now ORDER BY fireAt ASC")
    suspend fun due(now: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun byId(id: String): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE entryId = :entryId")
    suspend fun forEntry(entryId: String): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE personId = :personId")
    suspend fun forPerson(personId: String): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE type = :type LIMIT 1")
    suspend fun byType(type: String): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity)

    @Query("UPDATE reminders SET status = :status, firedAt = :at WHERE id = :id")
    suspend fun setStatus(id: String, status: String, at: Long?)

    @Query("UPDATE reminders SET status = 'SNOOZED', snoozedUntil = :until, fireAt = :until WHERE id = :id")
    suspend fun snooze(id: String, until: Long)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM reminders WHERE entryId = :entryId")
    suspend fun deleteForEntry(entryId: String)

    @Query("DELETE FROM reminders WHERE personId = :personId")
    suspend fun deleteForPerson(personId: String)

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()
}

@Dao
interface RecurringRuleDao {

    @Query("SELECT * FROM recurring_rules ORDER BY nextDate ASC")
    fun observeAll(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules ORDER BY nextDate ASC")
    suspend fun all(): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules WHERE active = 1 AND nextDate <= :today")
    suspend fun due(today: Long): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules WHERE id = :id")
    suspend fun byId(id: String): RecurringRuleEntity?

    @Query("SELECT * FROM recurring_rules WHERE personId = :personId")
    suspend fun forPerson(personId: String): List<RecurringRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: RecurringRuleEntity)

    @Query("UPDATE recurring_rules SET nextDate = :nextDate, lastGenerated = :lastGenerated WHERE id = :id")
    suspend fun advance(id: String, nextDate: Long, lastGenerated: Long)

    @Query("UPDATE recurring_rules SET active = :active WHERE id = :id")
    suspend fun setActive(id: String, active: Boolean)

    @Query("UPDATE recurring_rules SET skipCount = skipCount + 1 WHERE id = :id")
    suspend fun skipNext(id: String)

    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteAll()
}

@Dao
interface TemplateDao {

    @Query("SELECT * FROM templates ORDER BY useCount DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates ORDER BY useCount DESC, name COLLATE NOCASE")
    suspend fun all(): List<TemplateEntity>

    @Query("SELECT * FROM templates WHERE id = :id")
    suspend fun byId(id: String): TemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(template: TemplateEntity)

    @Query("UPDATE templates SET useCount = useCount + 1 WHERE id = :id")
    suspend fun recordUse(id: String)

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM templates")
    suspend fun deleteAll()
}

@Dao
interface AuditLogDao {

    @Query("SELECT * FROM audit_log ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_log ORDER BY createdAt DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<AuditLogEntity>

    @Query("SELECT * FROM audit_log WHERE entityType = :type AND entityId = :id ORDER BY createdAt DESC")
    suspend fun forEntity(type: String, id: String): List<AuditLogEntity>

    @Query("SELECT COUNT(*) FROM audit_log")
    suspend fun count(): Int

    @Insert
    suspend fun insert(entry: AuditLogEntity)

    @Query("DELETE FROM audit_log WHERE createdAt < :before")
    suspend fun prune(before: Long)

    @Query("DELETE FROM audit_log")
    suspend fun deleteAll()
}

@Dao
interface FilterPresetDao {

    @Query("SELECT * FROM filter_presets ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<FilterPresetEntity>>

    @Query("SELECT * FROM filter_presets ORDER BY name COLLATE NOCASE")
    suspend fun all(): List<FilterPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: FilterPresetEntity)

    @Query("DELETE FROM filter_presets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM filter_presets")
    suspend fun deleteAll()
}

@Dao
interface SettingDao {

    @Query("SELECT * FROM app_settings WHERE `key` = :key LIMIT 1")
    suspend fun byKey(key: String): SettingEntity?

    @Query("SELECT * FROM app_settings")
    suspend fun all(): List<SettingEntity>

    @Query("SELECT * FROM app_settings")
    fun observeAll(): Flow<List<SettingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: SettingEntity)

    @Query("DELETE FROM app_settings WHERE `key` = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM app_settings")
    suspend fun deleteAll()
}

/** Everything that must happen atomically goes through this. */
@Dao
interface MaintenanceDao {

    @Transaction
    suspend fun wipeAll(
        personDao: PersonDao,
        entryDao: EntryDao,
        itemDao: ItemDao,
        attachmentDao: AttachmentDao,
        categoryDao: CategoryDao,
        reminderDao: ReminderDao,
        recurringRuleDao: RecurringRuleDao,
        templateDao: TemplateDao,
        auditLogDao: AuditLogDao,
        filterPresetDao: FilterPresetDao,
        settingDao: SettingDao,
    ) {
        attachmentDao.deleteAll()
        itemDao.deleteAll()
        entryDao.deleteAll()
        personDao.deleteAll()
        categoryDao.deleteAll()
        reminderDao.deleteAll()
        recurringRuleDao.deleteAll()
        templateDao.deleteAll()
        auditLogDao.deleteAll()
        filterPresetDao.deleteAll()
        settingDao.deleteAll()
    }
}
