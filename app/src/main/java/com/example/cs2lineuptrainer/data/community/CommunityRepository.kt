package com.example.cs2lineuptrainer.data.community

import com.example.cs2lineuptrainer.domain.CommunityLineup
import com.example.cs2lineuptrainer.domain.MapInfo
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import retrofit2.HttpException
import java.io.IOException

// Ошибка загрузки с текстом, который можно показать пользователю. Благодаря ей остальное приложение
// не знает ни про Retrofit, ни про коды ответов.
class CommunityException(message: String, cause: Throwable? = null) : Exception(message, cause)

// Единственная точка входа для комьюнити-лайнапов (как ProgressRepository для прогресса).
interface CommunityRepository {
    // Лайнапы сообщества для карты. Если загрузить не удалось, бросает CommunityException.
    suspend fun getLineups(map: MapInfo): List<CommunityLineup>
}

class RemoteCommunityRepository(private val databaseUrl: String) : CommunityRepository {

    // Создаётся при первом запросе: без адреса базы Retrofit построить нельзя.
    private val api by lazy { createCommunityApi(databaseUrl) }

    override suspend fun getLineups(map: MapInfo): List<CommunityLineup> {
        if (databaseUrl.isBlank()) {
            throw CommunityException("Адрес базы Firebase не задан. Впишите его в CommunityConfig.kt")
        }
        try {
            return parse(api.getLineups(orderBy = "\"mapId\"", equalTo = "\"${map.id}\""), map)
        } catch (e: HttpException) {
            throw CommunityException("Сервер ответил ошибкой ${e.code()}. Проверьте адрес базы и правила доступа", e)
        } catch (e: IOException) {
            throw CommunityException("Нет соединения с сервером. Проверьте интернет", e)
        } catch (e: SerializationException) {
            throw CommunityException("Сервер прислал данные в неожиданном формате", e)
        } catch (e: IllegalArgumentException) {
            throw CommunityException("Неверный адрес базы Firebase в CommunityConfig.kt", e)
        }
    }

    // null = записей нет. Испорченная запись пропускается и не ломает весь список.
    private fun parse(body: JsonElement, map: MapInfo): List<CommunityLineup> {
        if (body is JsonNull) return emptyList()
        val records = body as? JsonObject ?: throw SerializationException("Ожидался объект с записями")
        return records.mapNotNull { (id, element) -> decode(element)?.toDomain(id, map) }
            .sortedBy { it.title }
    }

    private fun decode(element: JsonElement): CommunityLineupDto? =
        try {
            CommunityJson.decodeFromJsonElement(CommunityLineupDto.serializer(), element)
        } catch (e: IllegalArgumentException) { // SerializationException - его наследник
            null
        }
}
