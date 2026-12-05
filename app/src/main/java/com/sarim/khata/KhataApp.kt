package com.sarim.khata

import android.app.Application
import android.util.Log
import com.sarim.khata.data.KhataDatabase
import com.sarim.khata.data.Repository
import com.sarim.khata.data.SystemClock
import java.io.File

/**
 * Owns the database and the repository for the life of the process.
 *
 * Nothing here logs a name, a note or an amount: the only thing that ever reaches
 * logcat is the count of rows at startup, and only in debug builds.
 */
class KhataApp : Application() {

    lateinit var database: KhataDatabase
        private set

    lateinit var repository: Repository
        private set

    /** Where automatic backups are written: `files/backups/`. */
    val backupDir: File by lazy { File(filesDir, "backups").apply { mkdirs() } }

    /** Where attachment files are written: `files/attachments/`. */
    val attachmentDir: File by lazy { File(filesDir, "attachments").apply { mkdirs() } }

    override fun onCreate() {
        super.onCreate()
        database = KhataDatabase.get(this)
        repository = Repository(database, SystemClock)
        if (BuildConfig.DEBUG) {
            Log.i(TAG, "Khata started; database at ${database.openHelper.databaseName}")
        }
    }

    companion object {
        private const val TAG = "Khata"
    }
}
