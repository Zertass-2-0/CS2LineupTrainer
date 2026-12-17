package com.example.cs2lineuptrainer.data.local

import com.example.cs2lineuptrainer.domain.Area
import com.example.cs2lineuptrainer.domain.CommunityLineup
import com.example.cs2lineuptrainer.domain.GrenadeType
import com.example.cs2lineuptrainer.domain.LineupProgress
import com.example.cs2lineuptrainer.domain.MouseButtons
import com.example.cs2lineuptrainer.domain.Movement
import com.example.cs2lineuptrainer.domain.NamedPoint
import com.example.cs2lineuptrainer.domain.Side
import com.example.cs2lineuptrainer.domain.ThrowModifier
import com.example.cs2lineuptrainer.domain.ThrowType

// Перевод между таблицами базы (Entity) и моделями приложения (domain).

fun LineupProgressEntity.toDomain() = LineupProgress(lineupId, correctStreak, missStreak, learned)

fun LineupProgress.toEntity() = LineupProgressEntity(lineupId, correctStreak, missStreak, learned)

fun CommunityLineup.toEntity(cachedAt: Long) = CommunityLineupEntity(
    id = id,
    mapId = mapId,
    title = title,
    description = description,
    author = author,
    grenade = grenade.name,
    side = side.name,
    area = area.name,
    modifier = throwType.modifier.name,
    movement = throwType.movement.name,
    jump = throwType.jump,
    buttons = throwType.buttons.name,
    originX = origin.x,
    originY = origin.y,
    targetX = target.x,
    targetY = target.y,
    imageUrl = imageUrl,
    cachedAt = cachedAt,
)

// null = запись в кэше не читается (например, после обновления приложения исчезло значение enum): такую пропускаем.
fun CachedLineupWithFavorite.toDomain(): CommunityLineup? = runCatching {
    CommunityLineup(
        id = lineup.id,
        mapId = lineup.mapId,
        title = lineup.title,
        description = lineup.description,
        author = lineup.author,
        grenade = GrenadeType.valueOf(lineup.grenade),
        side = Side.valueOf(lineup.side),
        area = Area.valueOf(lineup.area),
        throwType = ThrowType(
            modifier = ThrowModifier.valueOf(lineup.modifier),
            movement = Movement.valueOf(lineup.movement),
            jump = lineup.jump,
            buttons = MouseButtons.valueOf(lineup.buttons),
        ),
        origin = NamedPoint("${lineup.id}_origin", "Позиция", lineup.originX, lineup.originY),
        target = NamedPoint("${lineup.id}_target", "Цель", lineup.targetX, lineup.targetY),
        imageUrl = lineup.imageUrl,
        isFavorite = favorite != null,
    )
}.getOrNull()
