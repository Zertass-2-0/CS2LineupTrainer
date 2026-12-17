package com.example.cs2lineuptrainer.domain

// Лайнап, добавленный сообществом: приходит из сети. В отличие от встроенного Lineup, картинка у него по ссылке,
// и в Тренировке и Статистике он не участвует.
data class CommunityLineup(
    val id: String,
    val mapId: String,
    val title: String,
    val description: String,
    val author: String,
    val grenade: GrenadeType,
    val side: Side,
    val area: Area,
    val throwType: ThrowType,
    val origin: NamedPoint,
    val target: NamedPoint,
    val imageUrl: String,   // пустая строка = картинки нет
    val isFavorite: Boolean = false,   // отметка пользователя, хранится в базе, а не приходит из сети
)
