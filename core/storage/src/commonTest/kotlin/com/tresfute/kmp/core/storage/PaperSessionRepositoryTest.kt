package com.tresfute.kmp.core.storage

import com.tresfute.kmp.core.engine.Action
import com.tresfute.kmp.core.engine.DieColor
import com.tresfute.kmp.core.engine.PaperSessionEngine
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PaperSessionRepositoryTest {

    @Test
    fun savesLoadsAndClearsPaperSessionsCleanly() = runTest {
        val storage = InMemorySessionStorage()
        val repository = DefaultPaperSessionRepository(storage)

        assertNull(repository.loadOrNull())

        val initial = PaperSessionEngine.createSession(listOf("Alice", "Bob", "Charlie"), 99L)
        val rolled = PaperSessionEngine.applyPaperAction(
            initial,
            Action.Roll,
            mapOf(
                DieColor.YELLOW to 3,
                DieColor.BLUE to 4,
                DieColor.GREEN to 2,
                DieColor.ORANGE to 5,
                DieColor.PURPLE to 6,
                DieColor.WHITE to 1,
            ),
        )
        repository.save(rolled)

        assertEquals(rolled, repository.loadOrNull())
        assertEquals(rolled, repository.importBackupJson(repository.exportBackupJson(rolled)))

        repository.clear()
        assertNull(repository.loadOrNull())
    }

    @Test
    fun returnsNullGracefullyWhenStoredPayloadIsCorrupt() = runTest {
        val repository = DefaultPaperSessionRepository(InMemorySessionStorage("{corrupt"))
        assertNull(repository.loadOrNull())
    }
}
