package com.example.cs2lineuptrainer.data.community

import com.example.cs2lineuptrainer.domain.Area
import com.example.cs2lineuptrainer.domain.CommunityLineup
import com.example.cs2lineuptrainer.domain.GrenadeType
import com.example.cs2lineuptrainer.domain.MapInfo
import com.example.cs2lineuptrainer.domain.MouseButtons
import com.example.cs2lineuptrainer.domain.Movement
import com.example.cs2lineuptrainer.domain.NamedPoint
import com.example.cs2lineuptrainer.domain.Side
import com.example.cs2lineuptrainer.domain.ThrowModifier
import com.example.cs2lineuptrainer.domain.ThrowType
import com.example.cs2lineuptrainer.domain.worldToRadar
import kotlinx.serialization.Serializable

// Одна запись так, как она лежит в базе (DTO = data transfer object). Всё может отсутствовать:
// данные приходят из сети, поэтому проверяем их при переводе в модель приложения (toDomain).
// originX/originY и targetX/targetY - игровые координаты из getpos (первые два числа).
@Serializable
data class CommunityLineupDto(
    val mapId: String? = null,
    val title: String? = null,
    val description: String? = null,
    val author: String? = null,
    val grenade: String? = null,
    val side: String? = null,
    val area: String? = null,
    val modifier: String? = "none",
    val movement: String? = "stand",
    val jump: Boolean = false,
    val buttons: String? = null,
    val originX: Float? = null,
    val originY: Float? = null,
    val targetX: Float? = null,
    val targetY: Float? = null,
    val imageUrl: String? = null,
)

// Значение enum по имени без учёта регистра ("forward_run" -> FORWARD_RUN) или null, если такого нет.
private inline fun <reified T : Enum<T>> enumOrNull(value: String?): T? =
    enumValues<T>().firstOrNull { it.name.equals(value, ignoreCase = true) }

// Перевод записи из сети в модель приложения. null = запись неполная или неверная, такую пропускаем.
// Игровые координаты переводятся в точки на радаре по калибровке карты, лежащей в приложении.
fun CommunityLineupDto.toDomain(id: String, map: MapInfo): CommunityLineup? {
    if (mapId != map.id) return null
    val calibration = map.calibration ?: return null
    val name = title?.takeIf { it.isNotBlank() } ?: return null
    val throwType = ThrowType(
        modifier = enumOrNull<ThrowModifier>(modifier) ?: return null,
        movement = enumOrNull<Movement>(movement) ?: return null,
        jump = jump,
        buttons = enumOrNull<MouseButtons>(buttons) ?: return null,
    )
    val from = worldToRadar(calibration, originX ?: return null, originY ?: return null)
    val to = worldToRadar(calibration, targetX ?: return null, targetY ?: return null)

    return CommunityLineup(
        id = id,
        mapId = map.id,
        title = name,
        description = description.orEmpty(),
        author = author?.takeIf { it.isNotBlank() } ?: "Аноним",
        grenade = enumOrNull<GrenadeType>(grenade) ?: return null,
        side = enumOrNull<Side>(side) ?: return null,
        area = enumOrNull<Area>(area) ?: return null,
        throwType = throwType,
        origin = NamedPoint("${id}_origin", "Позиция", from.x, from.y),
        target = NamedPoint("${id}_target", "Цель", to.x, to.y),
        imageUrl = imageUrl.orEmpty(),
    )
}
