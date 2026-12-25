package com.framex.app.testing

import android.content.ContextWrapper
import android.content.SharedPreferences
import java.io.File

/**
 * A context with real app directories and in-memory legacy preference files. System services
 * and the package manager stay absent, so code that needs them takes its fallback path.
 */
internal class TestContext(
    private val root: File,
    private val preferenceFiles: MutableMap<String, Map<String, Any>> = mutableMapOf()
) : ContextWrapper(null) {

    override fun getFilesDir(): File = File(root, "files").apply { mkdirs() }

    override fun getPackageName(): String = "com.framex.app"

    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
        ReadOnlyPreferences(preferenceFiles[name].orEmpty())

    override fun deleteSharedPreferences(name: String?): Boolean = preferenceFiles.remove(name) != null

    fun hasPreferenceFile(name: String): Boolean = name in preferenceFiles
}

private class ReadOnlyPreferences(private val values: Map<String, Any>) : SharedPreferences {
    override fun getAll(): MutableMap<String, *> = values.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? = values[key] as? String ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String?, defValue: Int): Int = values[key] as? Int ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = values[key] as? Long ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = values[key] as? Float ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = values[key] as? Boolean ?: defValue
    override fun contains(key: String?): Boolean = key in values
    override fun edit(): SharedPreferences.Editor = throw UnsupportedOperationException("read only")
    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit
}
