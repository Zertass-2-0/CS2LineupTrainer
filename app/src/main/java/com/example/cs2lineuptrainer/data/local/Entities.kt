package com.example.cs2lineuptrainer.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

// Таблицы базы данных (Entity). Это отдельные классы от доменных моделей: база хранит простые типы
// (строки, числа), а приложение работает с enum и вложенными объектами. Перевод в обе стороны: Mappers.kt.

// Прогресс по одному встроенному лайнапу (то, что раньше жило в памяти и терялось при закрытии).
@Entity(tableName = "lineup_progress")
data class LineupProgressEntity(
    @PrimaryKey val lineupId: String,
    val correctStreak: Int,
    val missStreak: Int,
    val learned: Boolean,
)

// Кэш комьюнити-лайнапа, полученного из сети: по нему приложение работает без интернета.
// Позиции хранятся уже в координатах радара (0..1), enum - по имени.
@Entity(tableName = "community_lineups", indices = [Index("mapId")])
data class CommunityLineupEntity(
    @PrimaryKey val id: String,
    val mapId: String,
    val title: String,
    val description: String,
    val author: String,
    val grenade: String,
    val side: String,
    val area: String,
    val modifier: String,
    val movement: String,
    val jump: Boolean,
    val buttons: String,
    val originX: Float,
    val originY: Float,
    val targetX: Float,
    val targetY: Float,
    val imageUrl: String,
    @ColumnInfo(defaultValue = "0") val cachedAt: Long,
)

// Избранное пользователя. Отдельная таблица (а не колонка в кэше), потому что кэш при обновлении
// заменяется целиком, а избранное должно пережить обновление.
@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val lineupId: String,
    val addedAt: Long,
)

// Связь «один к одному или ничего»: лайнап из кэша и его отметка в избранном (null = не в избранном).
data class CachedLineupWithFavorite(
    @Embedded val lineup: CommunityLineupEntity,
    @Relation(parentColumn = "id", entityColumn = "lineupId")
    val favorite: FavoriteEntity?,
)

// Событие интереса вошедшего пользователя: открыл лайнап или ответил на вопрос тренировки.
// По этим строкам считается личная статистика «какими картами и гранатами интересуюсь». userId отделяет людей на одном телефоне.
@Entity(tableName = "view_events", indices = [Index("userId", "mapId")])
data class ViewEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val mapId: String,
    val grenade: String,
    val kind: String,
    val lineupId: String,
    val at: Long,
)

// Результат группировки: подпись (id карты или тип гранаты) и число событий.
data class InterestRow(val label: String, val count: Int)
