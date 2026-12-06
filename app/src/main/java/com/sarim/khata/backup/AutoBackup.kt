package com.sarim.khata.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.sarim.khata.data.AppSettings
import com.sarim.khata.data.AutoBackupFrequency
import com.sarim.khata.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The automatic backup, made real.
 *
 * The preference alone used to do nothing: there was a frequency, a keep count and
 * no file. This is the part that actually writes one. It puts a plain v2 JSON file
 * — the same bytes the manual export produces, through [Repository.exportV2] — into
 * a folder the user picked with the system picker, then trims the old ones so a
 * daily schedule cannot fill the card.
 *
 * Two rules hold the whole thing together:
 *
 *  - Nothing here throws. Every entry point returns a sentence a person can read,
 *    because the only caller is a screen or a worker that has nowhere to put a
 *    stack trace. A backup that failed silently is worse than one that says so.
 *  - Nothing here invents a format. The file is whatever the export already
 *    writes, so an automatic file imports exactly like a manual one.
 */
object AutoBackup {

    /** Every file this object writes starts with this, which is how [prune] finds them. */
    const val FILE_PREFIX = "khata-auto-"

    private const val SUFFIX = ".json"
    private const val MIME_JSON = "application/json"

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val WEEK_MS = 7L * DAY_MS

    /**
     * Writes one v2 JSON backup into the chosen SAF folder. Returns a human message.
     *
     * The message is either `"ok 12 people 155 entries"` or a sentence explaining
     * what stopped it, and it is written back to [AppSettings.lastAutoBackupResult]
     * so the settings screen can show it without holding any state of its own.
     * [AppSettings.lastAutoBackupAt] only moves forward on success, so a failure is
     * retried on the next run rather than being hidden behind a fresh timestamp.
     */
    suspend fun runNow(
        context: Context,
        repository: Repository,
        settings: AppSettings,
    ): String = withContext(Dispatchers.IO) {
        val result = runCatching { write(context, repository, settings) }
            .getOrElse { e -> "Backup failed: ${e.friendly()}" }
        remember(repository, result)
        result
    }

    /** True when a backup is due given frequency + lastAutoBackupAt. */
    fun isDue(settings: AppSettings, nowMillis: Long): Boolean {
        val last = settings.lastAutoBackupAt
        return when (settings.autoBackup) {
            AutoBackupFrequency.OFF -> false
            AutoBackupFrequency.DAILY -> nowMillis - last >= DAY_MS
            AutoBackupFrequency.WEEKLY -> nowMillis - last >= WEEK_MS
        }
    }

    /**
     * Deletes all but the newest [keep] `khata-auto-*.json` files in the folder.
     *
     * Only files this object wrote are touched: anything the user saved by hand
     * from the export screen keeps its place. Oldest is by the provider's
     * `lastModified`, not by the name, because a file copied into the folder later
     * still counts as new.
     */
    suspend fun prune(context: Context, folderUri: Uri, keep: Int) = withContext(Dispatchers.IO) {
        runCatching {
            val folder = DocumentFile.fromTreeUri(context, folderUri) ?: return@runCatching
            val ours = folder.listFiles()
                .filter { file ->
                    val name = file.name.orEmpty()
                    file.isFile && name.startsWith(FILE_PREFIX) && name.endsWith(SUFFIX)
                }
                .sortedByDescending { it.lastModified() }
            ours.drop(keep.coerceAtLeast(1)).forEach { old ->
                runCatching { old.delete() }
            }
        }
        Unit
    }

    // ---- The write itself -------------------------------------------------

    private suspend fun write(
        context: Context,
        repository: Repository,
        settings: AppSettings,
    ): String {
        val rawUri = settings.autoBackupFolderUri
        if (rawUri.isBlank()) return "No folder chosen yet."

        val folderUri = runCatching { Uri.parse(rawUri) }.getOrNull()
            ?: return "That folder address is not readable. Choose the folder again."

        val folder = DocumentFile.fromTreeUri(context, folderUri)
            ?: return "That folder is no longer available. Choose it again."
        if (!folder.exists()) return "That folder is gone. Choose it again."
        if (!folder.canWrite()) {
            return "Khata cannot write to \"${folder.name.orEmpty()}\". Choose the folder again."
        }

        val name = fileName(System.currentTimeMillis())

        // Two runs inside the same minute would collide. createFile() would quietly
        // make "khata-auto-… (1).json", so clear the slot first and keep the name exact.
        folder.findFile(name)?.let { existing -> runCatching { existing.delete() } }

        val created = folder.createFile(MIME_JSON, name)
            ?: return "Could not create $name in \"${folder.name.orEmpty()}\"."

        val json = repository.exportV2()
        val stream = context.contentResolver.openOutputStream(created.uri)
            ?: return "Could not open $name for writing."
        stream.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.flush()
        }

        // Read it back rather than trusting the write. A provider that accepted the
        // stream and stored nothing is the one failure a user would never notice.
        val written = DocumentFile.fromSingleUri(context, created.uri)
        if (written == null || !written.exists() || written.length() <= 0L) {
            runCatching { created.delete() }
            return "Wrote $name but it came back empty."
        }

        prune(context, folderUri, settings.autoBackupKeep)

        val people = repository.allPeople().size
        val entries = repository.allEntries().size
        return "ok $people people $entries entries"
    }

    /** `khata-auto-2026-12-06-1612.json` — sorts as text, and reads as a date. */
    private fun fileName(nowMillis: Long): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date(nowMillis))
        return "$FILE_PREFIX$stamp$SUFFIX"
    }

    /**
     * Puts the outcome where the settings screen reads it.
     *
     * Best effort on purpose: a book that cannot record the result has already had
     * a worse problem, and returning the message matters more than persisting it.
     */
    private suspend fun remember(repository: Repository, result: String) {
        val ok = result.startsWith("ok ")
        runCatching {
            repository.settings.update { current ->
                current.copy(
                    lastAutoBackupAt = if (ok) System.currentTimeMillis() else current.lastAutoBackupAt,
                    lastAutoBackupResult = result,
                )
            }
        }
    }

    /** An exception's message, or its type when it has none. Never blank. */
    private fun Throwable.friendly(): String =
        message?.takeIf { it.isNotBlank() } ?: this::class.java.simpleName.ifBlank { "unknown error" }
}
