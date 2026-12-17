package com.example.cs2lineuptrainer.data.community

import com.example.cs2lineuptrainer.data.local.CommunityDao
import com.example.cs2lineuptrainer.data.local.FavoriteEntity
import com.example.cs2lineuptrainer.data.local.toDomain
import com.example.cs2lineuptrainer.data.local.toEntity
import com.example.cs2lineuptrainer.domain.CommunityLineup
import com.example.cs2lineuptrainer.domain.MapInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Единственная точка входа для комьюнити-лайнапов (как ProgressRepository для прогресса).
// Принцип «сначала база»: экран всегда читает данные из Room (observeLineups), а сеть только обновляет базу (refresh).
// Поэтому без интернета видны ранее загруженные лайнапы, а при появлении новых данных экран обновляется сам.
interface CommunityRepository {
    // Лайнапы карты из базы. Выдаёт новый список при любом изменении таблиц (обновление кэша, избранное).
    fun observeLineups(mapId: String): Flow<List<CommunityLineup>>

    // Загрузить свежие данные из сети в базу. При неудаче бросает CommunityException, а кэш остаётся нетронутым.
    suspend fun refresh(map: MapInfo)

    suspend fun setFavorite(lineupId: String, favorite: Boolean)
}

class OfflineFirstCommunityRepository(
    private val remote: CommunityRemoteDataSource,
    private val dao: CommunityDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : CommunityRepository {

    override fun observeLineups(mapId: String): Flow<List<CommunityLineup>> =
        dao.observeByMap(mapId).map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun refresh(map: MapInfo) {
        val fresh = remote.fetch(map)   // при ошибке исключение вылетает отсюда, база не трогается
        val now = clock()
        dao.replaceForMap(map.id, fresh.map { it.toEntity(now) })
    }

    override suspend fun setFavorite(lineupId: String, favorite: Boolean) {
        if (favorite) dao.addFavorite(FavoriteEntity(lineupId, clock())) else dao.removeFavorite(lineupId)
    }
}
