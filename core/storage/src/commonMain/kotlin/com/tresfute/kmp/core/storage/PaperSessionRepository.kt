package com.tresfute.kmp.core.storage

import com.tresfute.kmp.core.engine.PaperSession
import com.tresfute.kmp.core.engine.PaperSessionEngine

/**
 * Low-level key-value persistence abstraction for serialized paper-session JSON.
 */
public interface SessionStorage {
    public suspend fun readSessionJson(): String?

    public suspend fun writeSessionJson(json: String)

    public suspend fun clear()
}

/**
 * Platform-backed [SessionStorage] storing session JSON in the platform's local app data folder.
 */
public expect fun createPlatformSessionStorage(): SessionStorage

/**
 * High-level repository coordinating local persistence and backup import/export of [PaperSession]s.
 */
public interface PaperSessionRepository {
    public suspend fun loadOrNull(): PaperSession?

    public suspend fun save(session: PaperSession)

    public suspend fun clear()

    public fun exportBackupJson(session: PaperSession): String

    public fun importBackupJson(rawJson: String): PaperSession
}

/**
 * Default [PaperSessionRepository] backed by a [SessionStorage].
 */
public class DefaultPaperSessionRepository(
    private val storage: SessionStorage,
) : PaperSessionRepository {

    override suspend fun loadOrNull(): PaperSession? {
        val raw = storage.readSessionJson() ?: return null
        return runCatching { PaperSessionEngine.restoreSession(raw) }.getOrNull()
    }

    override suspend fun save(session: PaperSession) {
        storage.writeSessionJson(PaperSessionEngine.encodeBackup(session))
    }

    override suspend fun clear() {
        storage.clear()
    }

    override fun exportBackupJson(session: PaperSession): String = PaperSessionEngine.encodeBackup(session)

    override fun importBackupJson(rawJson: String): PaperSession = PaperSessionEngine.restoreSession(rawJson)
}

/**
 * Deterministic in-memory [SessionStorage] suitable for unit tests and previews.
 */
public class InMemorySessionStorage(
    initialJson: String? = null,
) : SessionStorage {
    private var stored: String? = initialJson

    override suspend fun readSessionJson(): String? = stored

    override suspend fun writeSessionJson(json: String) {
        stored = json
    }

    override suspend fun clear() {
        stored = null
    }
}
