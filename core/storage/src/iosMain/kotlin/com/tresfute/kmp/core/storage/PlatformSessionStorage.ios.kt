package com.tresfute.kmp.core.storage

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class IosFileSessionStorage : SessionStorage {
    private fun sessionPath(): String? {
        val manager = NSFileManager.defaultManager
        val docsUrl: NSURL = manager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        ) ?: return null
        return docsUrl.URLByAppendingPathComponent("paper-session.json")?.path
    }

    override suspend fun readSessionJson(): String? = withContext(Dispatchers.Default) {
        val path = sessionPath() ?: return@withContext null
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return@withContext null
        NSString.stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null)
    }

    override suspend fun writeSessionJson(json: String) = withContext(Dispatchers.Default) {
        val path = sessionPath() ?: return@withContext
        val nsString = NSString.create(string = json)
        nsString.writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
        Unit
    }

    override suspend fun clear() = withContext(Dispatchers.Default) {
        val path = sessionPath() ?: return@withContext
        if (NSFileManager.defaultManager.fileExistsAtPath(path)) {
            NSFileManager.defaultManager.removeItemAtPath(path, error = null)
        }
        Unit
    }
}

public actual fun createPlatformSessionStorage(): SessionStorage = IosFileSessionStorage()
