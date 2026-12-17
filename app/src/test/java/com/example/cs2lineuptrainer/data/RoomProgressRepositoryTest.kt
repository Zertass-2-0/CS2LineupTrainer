package com.example.cs2lineuptrainer.data

import com.example.cs2lineuptrainer.data.local.LineupProgressEntity
import com.example.cs2lineuptrainer.data.local.ProgressDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Логика репозитория прогресса проверяется на поддельном DAO: «база» тут просто переменная,
// которую можно передать новому экземпляру репозитория, как будто приложение перезапустили.
class RoomProgressRepositoryTest {

    private class FakeDao : ProgressDao {
        val rows = MutableStateFlow<Map<String, LineupProgressEntity>>(emptyMap())
        override fun observeAll(): Flow<List<LineupProgressEntity>> = rows.map { it.values.toList() }
        override suspend fun get(lineupId: String) = rows.value[lineupId]
        override suspend fun upsert(entity: LineupProgressEntity) {
            rows.value = rows.value + (entity.lineupId to entity)
        }
        override suspend fun deleteAll() {
            rows.value = emptyMap()
        }
    }

    private val dao = FakeDao()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private fun repository() = RoomProgressRepository(dao, scope)

    @Test
    fun recordAttempt_isWrittenToDatabase() = runBlocking {
        val repo = repository()
        repo.recordAttempt("a", true)
        repo.recordAttempt("a", true)
        assertEquals(2, dao.rows.value["a"]?.correctStreak)
        assertEquals(2, repo.progress.value["a"]?.correctStreak)
    }

    @Test
    fun learnedAfterThreeHits() = runBlocking {
        val repo = repository()
        repeat(3) { repo.recordAttempt("a", true) }
        assertEquals(true, repo.progress.value["a"]?.learned)
    }

    // «Перезапуск приложения»: новый репозиторий над той же базой сразу видит прежний прогресс.
    @Test
    fun progressSurvivesRestart() = runBlocking {
        repository().recordAttempt("a", true)
        val afterRestart = repository()
        assertEquals(1, afterRestart.progress.value["a"]?.correctStreak)
    }

    @Test
    fun resetAll_clearsDatabaseAndState() = runBlocking {
        val repo = repository()
        repo.recordAttempt("a", true)
        repo.resetAll()
        assertTrue(dao.rows.value.isEmpty())
        assertTrue(repo.progress.value.isEmpty())
    }
}
