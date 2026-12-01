package com.example.cs2lineuptrainer.data.community

import com.example.cs2lineuptrainer.data.CacheData
import com.example.cs2lineuptrainer.data.MirageData
import com.example.cs2lineuptrainer.domain.MapInfo
import com.example.cs2lineuptrainer.domain.Movement
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

// Настоящие Retrofit и репозиторий, но вместо Firebase локальный поддельный сервер.
class CommunityRepositoryTest {

    private val server = MockWebServer().apply { start() }
    private val repository = RemoteCommunityRepository(server.url("/").toString())

    @After
    fun tearDown() = server.shutdown()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))

    private fun load(map: MapInfo = CacheData.map) = runBlocking { repository.getLineups(map) }

    private fun errorMessage(): String =
        try {
            load()
            fail("Ожидалась CommunityException")
            ""
        } catch (e: CommunityException) {
            e.message.orEmpty()
        }

    // Файл с тестовыми данными, который пользователь импортирует в Firebase, должен читаться приложением.
    private val sample = File("../firebase/sample_data.json").readText()
    private val sampleRecords = sample.substringAfter("\"community_lineups\":").trim().removeSuffix("}")

    @Test
    fun sampleData_isReadByTheApp() {
        answer(sampleRecords)
        val cache = load()
        assertEquals(2, cache.size)
        assertTrue(cache.all { it.origin.x in 0f..1f && it.origin.y in 0f..1f })
        assertTrue(cache.any { it.throwType.movement == Movement.FORWARD_RUN && it.throwType.jump })

        answer(sampleRecords)
        assertEquals(listOf("sample_mirage_1"), load(MirageData.map).map { it.id })
    }

    @Test
    fun request_filtersByMapOnServer() {
        answer("null")
        load()
        val url = server.takeRequest().requestUrl!!
        assertEquals("/community_lineups.json", url.encodedPath)
        assertEquals("\"mapId\"", url.queryParameter("orderBy"))
        assertEquals("\"cache\"", url.queryParameter("equalTo"))
    }

    @Test
    fun nullOrEmptyBody_isEmptyList() {
        answer("null")
        assertTrue(load().isEmpty())
        answer("{}")
        assertTrue(load().isEmpty())
    }

    @Test
    fun brokenRecords_areSkippedAndTheRestIsShown() {
        val good = """{"mapId":"cache","title":"ok","grenade":"smoke","side":"t","area":"a","buttons":"lmb",
            "originX":0,"originY":0,"targetX":1,"targetY":1,"extra":"поле, которого приложение не знает"}"""
        answer(
            """{"good":$good,"noTitle":{"mapId":"cache"},"wrongType":{"mapId":"cache","jump":"да"},"text":"мусор"}""",
        )
        val lineups = load()
        assertEquals(listOf("good"), lineups.map { it.id })
        assertEquals("Аноним", lineups.single().author)
    }

    @Test
    fun httpError_becomesReadableMessage() {
        answer("""{"error":"Permission denied"}""", code = 401)
        assertTrue(errorMessage().contains("401"))
    }

    @Test
    fun notJson_becomesReadableMessage() {
        answer("<html>это не JSON</html>")
        assertTrue(errorMessage().isNotBlank())
    }

    @Test
    fun connectionFailure_becomesReadableMessage() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertTrue(errorMessage().contains("соединения") || errorMessage().isNotBlank())
    }

    @Test
    fun emptyDatabaseUrl_explainsWhatToDo() {
        try {
            runBlocking { RemoteCommunityRepository("").getLineups(CacheData.map) }
            fail("Ожидалась CommunityException")
        } catch (e: CommunityException) {
            assertTrue(e.message.orEmpty().contains("CommunityConfig"))
        }
    }
}
