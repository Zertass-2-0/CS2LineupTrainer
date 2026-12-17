package com.example.cs2lineuptrainer.data

import com.example.cs2lineuptrainer.data.local.ProgressDao
import com.example.cs2lineuptrainer.data.local.toDomain
import com.example.cs2lineuptrainer.data.local.toEntity
import com.example.cs2lineuptrainer.domain.LineupProgress
import com.example.cs2lineuptrainer.domain.afterAttempt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

// Прогресс в базе Room: переживает закрытие приложения.
// Источник правды - таблица; StateFlow ниже её зеркало в памяти, чтобы остальной код мог читать .value.
// Правила «выучен» не здесь, а в чистой функции LineupProgress.afterAttempt.
class RoomProgressRepository(
    private val dao: ProgressDao,
    scope: CoroutineScope,
) : ProgressRepository {

    private val _progress = MutableStateFlow<Map<String, LineupProgress>>(emptyMap())
    override val progress: StateFlow<Map<String, LineupProgress>> = _progress.asStateFlow()

    init {
        // Любое изменение таблицы (откуда бы оно ни пришло) попадает в зеркало.
        dao.observeAll()
            .map { rows -> rows.map { it.toDomain() }.associateBy { it.lineupId } }
            .onEach { _progress.value = it }
            .launchIn(scope)
    }

    override suspend fun recordAttempt(lineupId: String, hit: Boolean) {
        val old = dao.get(lineupId)?.toDomain() ?: LineupProgress(lineupId)
        val updated = old.afterAttempt(hit)
        dao.upsert(updated.toEntity())
        // Сразу обновляем зеркало: вызывающий код читает .value сразу после записи, не дожидаясь Flow из базы.
        _progress.update { it + (lineupId to updated) }
    }

    override suspend fun importAll(items: Collection<LineupProgress>) {
        items.forEach { dao.upsert(it.toEntity()) }
        _progress.update { it + items.associateBy { item -> item.lineupId } }
    }

    override suspend fun resetAll() {
        dao.deleteAll()
        _progress.value = emptyMap()
    }
}
