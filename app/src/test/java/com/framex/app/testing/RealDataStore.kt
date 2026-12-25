package com.framex.app.testing

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import org.junit.Assume.assumeFalse

/** One "process" worth of a real preferences file; [close] it before opening the file again. */
internal class RealDataStore(
    file: File,
    migrations: List<DataMigration<Preferences>> = emptyList()
) {
    private val job = SupervisorJob()

    val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        migrations = migrations,
        scope = CoroutineScope(job + Dispatchers.IO),
        produceFile = { file }
    )

    suspend fun close() = job.cancelAndJoin()

    companion object {
        /**
         * DataStore 1.0.0 replaces its file with a rename that Windows refuses once the file
         * exists, so tests that write more than once cannot run there. CI runs on Linux.
         */
        fun assumeRewritable() = assumeFalse(
            "DataStore 1.0.0 cannot rewrite a file on Windows",
            System.getProperty("os.name").startsWith("Windows")
        )
    }
}
