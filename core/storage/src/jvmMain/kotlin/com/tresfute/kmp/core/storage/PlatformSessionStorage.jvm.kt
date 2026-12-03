package com.tresfute.kmp.core.storage

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private class JvmFileSessionStorage(
    private val file: File,
) : SessionStorage {
    override suspend fun readSessionJson(): String? = withContext(Dispatchers.IO) {
        if (file.isFile) file.readText(Charsets.UTF_8) else null
    }

    override suspend fun writeSessionJson(json: String) = withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        file.writeText(json, Charsets.UTF_8)
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        if (file.exists()) file.delete()
        Unit
    }
}

public actual fun createPlatformSessionStorage(): SessionStorage {
    val baseDir = File(System.getProperty("user.home", "."), ".tres-fute-kmp")
    return JvmFileSessionStorage(File(baseDir, "paper-session.json"))
}
