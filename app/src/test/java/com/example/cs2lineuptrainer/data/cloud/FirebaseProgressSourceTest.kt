package com.example.cs2lineuptrainer.data.cloud

import com.example.cs2lineuptrainer.domain.LineupProgress
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FirebaseProgressSourceTest {

    private val server = MockWebServer().apply { start() }
    private val source = FirebaseProgressSource(server.url("/").toString())

    @After
    fun tearDown() = server.shutdown()

    private fun answer(body: String, code: Int = 200) = server.enqueue(MockResponse().setResponseCode(code).setBody(body))

    @Test
    fun load_nullMeansNoProgress() = runBlocking {
        answer("null")
        assertTrue(source.load("u1", "T").isEmpty())
    }

    @Test
    fun load_readsRecords_andSendsTokenAndPath() = runBlocking {
        answer("""{"a":{"correctStreak":2,"missStreak":0,"learned":false},"b":{"correctStreak":3,"learned":true},"bad":"текст"}""")
        val result = source.load("u1", "TOKEN")

        assertEquals(setOf("a", "b"), result.keys)   // испорченная запись пропущена
        assertEquals(LineupProgress("b", 3, 0, true), result["b"])
        val url = server.takeRequest().requestUrl!!
        assertEquals("/users/u1/progress.json", url.encodedPath)
        assertEquals("TOKEN", url.queryParameter("auth"))
    }

    @Test
    fun save_putsWholeMap() = runBlocking {
        answer("{}")
        source.save("u1", "T", mapOf("a" to LineupProgress("a", 2, 1, false)))
        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"a\"") && body.contains("\"correctStreak\":2"))
    }

    @Test
    fun forbidden_pointsToRules() {
        answer("""{"error":"Permission denied"}""", 401)
        try {
            runBlocking { source.load("u1", "T") }
            fail()
        } catch (e: CloudException) {
            assertTrue(e.message!!.contains("401") && e.message!!.contains("правила"))
        }
    }

    @Test
    fun noConnection_hasReadableMessage() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        try {
            runBlocking { source.load("u1", "T") }
            fail()
        } catch (e: CloudException) {
            assertTrue(e.message!!.contains("соединения"))
        }
    }
}
