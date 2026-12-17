package com.example.cs2lineuptrainer.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

// DAO (Data Access Object): SQL-запросы к таблицам. Room сам пишет их реализацию при сборке.
// Методы, возвращающие Flow, выдают новый список каждый раз, когда таблица меняется: интерфейс обновляется сам.

@Dao
interface ProgressDao {
    @Query("SELECT * FROM lineup_progress")
    fun observeAll(): Flow<List<LineupProgressEntity>>

    @Query("SELECT * FROM lineup_progress WHERE lineupId = :lineupId")
    suspend fun get(lineupId: String): LineupProgressEntity?

    // REPLACE: если запись про этот лайнап уже есть, она заменяется (создание и обновление одним вызовом).
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LineupProgressEntity)

    @Query("DELETE FROM lineup_progress")
    suspend fun deleteAll()
}

@Dao
abstract class CommunityDao {
    @Transaction
    @Query("SELECT * FROM community_lineups WHERE mapId = :mapId ORDER BY title")
    abstract fun observeByMap(mapId: String): Flow<List<CachedLineupWithFavorite>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(lineups: List<CommunityLineupEntity>)

    @Query("DELETE FROM community_lineups WHERE mapId = :mapId")
    abstract suspend fun deleteByMap(mapId: String)

    // Обновление кэша карты одной транзакцией: либо заменилось всё, либо ничего (экран не увидит пустой список посередине).
    @Transaction
    open suspend fun replaceForMap(mapId: String, lineups: List<CommunityLineupEntity>) {
        deleteByMap(mapId)
        insertAll(lineups)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE lineupId = :lineupId")
    abstract suspend fun removeFavorite(lineupId: String)
}

@Dao
interface InterestDao {
    @Insert
    suspend fun insert(event: ViewEventEntity)

    // GROUP BY считает события по картам прямо в базе; Flow обновляется после каждого нового события.
    @Query("SELECT mapId AS label, COUNT(*) AS count FROM view_events WHERE userId = :userId GROUP BY mapId ORDER BY count DESC")
    fun observeByMap(userId: String): Flow<List<InterestRow>>

    @Query("SELECT grenade AS label, COUNT(*) AS count FROM view_events WHERE userId = :userId GROUP BY grenade ORDER BY count DESC")
    fun observeByGrenade(userId: String): Flow<List<InterestRow>>

    // Когда пользователь последний раз отвечал на вопросы тренировки (null, если ни разу).
    @Query("SELECT MAX(at) FROM view_events WHERE userId = :userId AND kind = 'TRAIN'")
    suspend fun lastTrainedAt(userId: String): Long?

    @Query("DELETE FROM view_events WHERE userId = :userId")
    suspend fun deleteAll(userId: String)
}
