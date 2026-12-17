package com.example.cs2lineuptrainer.data.cloud

import com.example.cs2lineuptrainer.data.ProgressRepository
import com.example.cs2lineuptrainer.data.auth.AuthException
import com.example.cs2lineuptrainer.data.auth.AuthRepository
import com.example.cs2lineuptrainer.domain.LineupProgress
import com.example.cs2lineuptrainer.domain.mergeProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Done(val at: Long) : SyncStatus
    data class Failed(val message: String) : SyncStatus
}

// Синхронизация прогресса телефона с облаком для вошедшего пользователя.
interface ProgressSyncer {
    val status: StateFlow<SyncStatus>

    // true, если синхронизировалось. Ошибки не бросает: результат виден в status.
    suspend fun sync(): Boolean

    // То же, но только если прогресс изменился с прошлой удачной синхронизации (чтобы не слать лишние запросы).
    suspend fun syncIfChanged(): Boolean
}

class ProgressSync(
    private val auth: AuthRepository,
    private val local: ProgressRepository,
    private val remote: RemoteProgressSource,
    private val clock: () -> Long = System::currentTimeMillis,
) : ProgressSyncer {

    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    override val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private var lastSynced: Map<String, LineupProgress>? = null

    override suspend fun syncIfChanged(): Boolean =
        if (local.progress.value == lastSynced) false else sync()

    // Двусторонняя синхронизация: берём облачный прогресс, сливаем с локальным, сохраняем результат в обе стороны.
    override suspend fun sync(): Boolean {
        val uid = auth.session.value?.uid ?: return false   // гость: синхронизировать нечего
        _status.value = SyncStatus.Syncing
        return try {
            val token = auth.validToken()
            val merged = mergeProgress(local.progress.value, remote.load(uid, token))
            local.importAll(merged.values)
            remote.save(uid, token, merged)
            lastSynced = local.progress.value
            _status.value = SyncStatus.Done(clock())
            true
        } catch (e: AuthException) {
            _status.value = SyncStatus.Failed(e.message ?: "Нужно войти заново")
            false
        } catch (e: CloudException) {
            _status.value = SyncStatus.Failed(e.message ?: "Не удалось синхронизировать")
            false
        }
    }
}
