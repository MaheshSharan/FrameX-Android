package com.framex.app.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** A DataStore whose writes fail while [failing] is set, like a full disk. */
internal class FlakyDataStore : DataStore<Preferences> {
    @Volatile var failing = true
    override val data: Flow<Preferences> = flowOf(emptyPreferences())
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        if (failing) throw IOException("disk full")
        return transform(emptyPreferences())
    }
}

class FrameXPreferenceStoreFlushTest {

    @Test
    fun flushReportsAFailedWrite_untilTheSameKeyIsWrittenAgain() = runBlocking {
        val dataStore = FlakyDataStore()
        val store = FrameXPreferenceStore(dataStore)
        store.awaitLoaded()

        store.putBoolean("recovery", true)
        assertFalse(store.flush("recovery"))
        assertFalse(store.flush("recovery"))

        dataStore.failing = false
        store.putBoolean("recovery", true)
        assertTrue(store.flush("recovery"))
    }

    @Test
    fun aFailureOfOneKey_doesNotFailAnotherCallersFlush() = runBlocking {
        val dataStore = FlakyDataStore()
        val store = FrameXPreferenceStore(dataStore)
        store.awaitLoaded()

        store.putBoolean("tuning", true)
        assertTrue(store.flush("recovery"))
        assertFalse(store.flush("tuning"))
        assertFalse(store.flush())
    }

    @Test
    fun flushWithoutADataStore_isAlwaysDurable() = runBlocking {
        assertTrue(FrameXPreferenceStore().flush("recovery"))
    }
}
