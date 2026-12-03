package com.tresfute.kmp.core.storage

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Holds the application-scoped files directory configured once from Android `MainActivity` or `Application`.
 */
public object AndroidStorageContext {
    private var filesDir: File? = null

    public fun initialize(context: Context) {
        filesDir = context.applicationContext.filesDir
    }

    internal fun requireFilesDir(): File =
        filesDir ?: error("AndroidStorageContext.initialize(context) must be called before storage access.")
}

private class AndroidFileSessionStorage : SessionStorage {
    private fun sessionFile(): File = File(AndroidStorageContext.requireFilesDir(), "paper-session.json")

    override suspend fun readSessionJson(): String? = withContext(Dispatchers.IO) {
        val file = sessionFile()
        if (file.isFile) file.readText(Charsets.UTF_8) else null
    }

    override suspend fun writeSessionJson(json: String) = withContext(Dispatchers.IO) {
        val file = sessionFile()
        file.parentFile?.mkdirs()
        file.writeText(json, Charsets.UTF_8)
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        val file = sessionFile()
        if (file.exists()) file.delete()
        Unit
    }
}

public actual fun createPlatformSessionStorage(): SessionStorage = AndroidFileSessionStorage()
