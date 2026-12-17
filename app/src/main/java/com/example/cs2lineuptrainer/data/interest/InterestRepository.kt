package com.example.cs2lineuptrainer.data.interest

import com.example.cs2lineuptrainer.data.auth.AuthRepository
import com.example.cs2lineuptrainer.data.local.InterestDao
import com.example.cs2lineuptrainer.data.local.ViewEventEntity
import com.example.cs2lineuptrainer.domain.GrenadeType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

// Что считается «интересом»: посмотрел лайнап или потренировал его.
enum class InterestKind { VIEW, TRAIN }

// Доля в статистике: ключ (id карты или имя типа гранаты) и число событий.
data class InterestShare(val key: String, val count: Int)

data class InterestStats(
    val total: Int = 0,
    val maps: List<InterestShare> = emptyList(),
    val grenades: List<InterestShare> = emptyList(),
)

// Личная статистика интересов. Работает только для вошедшего пользователя: у гостя ничего не записывается.
interface InterestRepository {
    suspend fun record(mapId: String, grenade: GrenadeType, kind: InterestKind, lineupId: String)
    fun observe(): Flow<InterestStats>
    suspend fun lastTrainedAt(): Long?
    suspend fun clear()
}

// Заглушка по умолчанию: ничего не пишет (для тестов и мест, где статистика не нужна).
object NoInterests : InterestRepository {
    override suspend fun record(mapId: String, grenade: GrenadeType, kind: InterestKind, lineupId: String) = Unit
    override fun observe(): Flow<InterestStats> = flowOf(InterestStats())
    override suspend fun lastTrainedAt(): Long? = null
    override suspend fun clear() = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoomInterestRepository(
    private val dao: InterestDao,
    private val auth: AuthRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : InterestRepository {

    override suspend fun record(mapId: String, grenade: GrenadeType, kind: InterestKind, lineupId: String) {
        val uid = auth.session.value?.uid ?: return   // гость: не записываем
        dao.insert(ViewEventEntity(userId = uid, mapId = mapId, grenade = grenade.name, kind = kind.name, lineupId = lineupId, at = clock()))
    }

    // При смене пользователя подписка переключается на данные нового; у гостя статистика пуста.
    override fun observe(): Flow<InterestStats> = auth.session.flatMapLatest { session ->
        if (session == null) {
            flowOf(InterestStats())
        } else {
            combine(dao.observeByMap(session.uid), dao.observeByGrenade(session.uid)) { maps, grenades ->
                InterestStats(
                    total = maps.sumOf { it.count },
                    maps = maps.map { InterestShare(it.label, it.count) },
                    grenades = grenades.map { InterestShare(it.label, it.count) },
                )
            }
        }
    }

    override suspend fun lastTrainedAt(): Long? = auth.session.value?.uid?.let { dao.lastTrainedAt(it) }

    override suspend fun clear() {
        val uid = auth.session.value?.uid ?: return
        dao.deleteAll(uid)
    }
}
