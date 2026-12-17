package com.example.cs2lineuptrainer.data.cloud

import com.example.cs2lineuptrainer.data.community.CommunityJson
import com.example.cs2lineuptrainer.domain.LineupProgress
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException

// Как запись прогресса лежит в базе. Идентификатор лайнапа это ключ, поэтому в самой записи его нет.
@Serializable
data class ProgressDto(
    val correctStreak: Int = 0,
    val missStreak: Int = 0,
    val learned: Boolean = false,
)

// Ошибка облака с текстом, который можно показать пользователю.
class CloudException(message: String, cause: Throwable? = null) : Exception(message, cause)

// Источник облачного прогресса: только сеть, ничего не хранит.
interface RemoteProgressSource {
    suspend fun load(uid: String, token: String): Map<String, LineupProgress>
    suspend fun save(uid: String, token: String, progress: Map<String, LineupProgress>)
}

class FirebaseProgressSource(databaseUrl: String) : RemoteProgressSource {

    private val api: CloudProgressApi by lazy {
        Retrofit.Builder()
            .baseUrl(databaseUrl.trimEnd('/') + "/")
            .addConverterFactory(CommunityJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(CloudProgressApi::class.java)
    }

    override suspend fun load(uid: String, token: String): Map<String, LineupProgress> = call {
        val body = api.load(uid, token)
        if (body is JsonNull) return@call emptyMap()
        val records = body as? JsonObject ?: throw SerializationException("Ожидался объект с записями")
        records.mapNotNull { (id, element) ->
            // Испорченная запись пропускается и не ломает остальные.
            runCatching { CommunityJson.decodeFromJsonElement(ProgressDto.serializer(), element) }.getOrNull()
                ?.let { id to LineupProgress(id, it.correctStreak, it.missStreak, it.learned) }
        }.toMap()
    }

    override suspend fun save(uid: String, token: String, progress: Map<String, LineupProgress>) {
        call { api.save(uid, token, progress.mapValues { (_, p) -> ProgressDto(p.correctStreak, p.missStreak, p.learned) }) }
    }

    private suspend fun <T> call(block: suspend () -> T): T =
        try {
            block()
        } catch (e: HttpException) {
            val hint = if (e.code() == 401 || e.code() == 403) ". Проверьте правила базы (FIREBASE_SETUP.md)" else ""
            throw CloudException("Сервер ответил ошибкой ${e.code()}$hint", e)
        } catch (e: IOException) {
            throw CloudException("Нет соединения с сервером. Проверьте интернет", e)
        } catch (e: SerializationException) {
            throw CloudException("Сервер прислал данные в неожиданном формате", e)
        }
}
