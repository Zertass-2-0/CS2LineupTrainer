package com.example.cs2lineuptrainer.data.auth

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

// Настоящие Retrofit и репозиторий, вместо Firebase локальный поддельный сервер.
class FirebaseAuthRepositoryTest {

    private class MemoryStore(var saved: AuthSession? = null) : SessionStore {
        override fun load() = saved
        override fun save(session: AuthSession) { saved = session }
        override fun clear() { saved = null }
    }

    private val server = MockWebServer().apply { start() }
    private val store = MemoryStore()
    private var now = 1_000_000L

    private fun repository(apiKey: String = "key", sessionStore: SessionStore = store) = FirebaseAuthRepository(
        api = createIdentityApi(),
        store = sessionStore,
        apiKey = apiKey,
        identityUrl = server.url("/v1").toString().trimEnd('/'),
        tokenUrl = server.url("/token").toString(),
        clock = { now },
    )

    @After
    fun tearDown() = server.shutdown()

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))

    private val authOk = """{"localId":"u1","email":"a@b.co","idToken":"T1","refreshToken":"R1","expiresIn":"3600"}"""

    private fun failure(block: suspend () -> Unit): AuthException =
        try {
            runBlocking { block() }
            fail("Ожидалась AuthException")
            throw IllegalStateException()
        } catch (e: AuthException) {
            e
        }

    @Test
    fun signIn_savesSession_andSendsCredentials() = runBlocking {
        answer(authOk)
        val repo = repository()
        repo.signIn(" a@b.co ", "secret1")

        assertEquals("u1", repo.session.value?.uid)
        assertEquals("u1", store.saved?.uid)
        val request = server.takeRequest()
        assertEquals("/v1/accounts:signInWithPassword", request.requestUrl!!.encodedPath)
        assertEquals("key", request.requestUrl!!.queryParameter("key"))
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"email\":\"a@b.co\""))   // пробелы вокруг почты убраны
        assertTrue(body.contains("\"returnSecureToken\":true"))
    }

    @Test
    fun signUp_withName_updatesProfile() = runBlocking {
        answer(authOk)
        answer("""{"localId":"u1"}""")
        repository().signUp("a@b.co", "secret1", "Misha")

        assertEquals("/v1/accounts:signUp", server.takeRequest().requestUrl!!.encodedPath)
        val update = server.takeRequest()
        assertEquals("/v1/accounts:update", update.requestUrl!!.encodedPath)
        assertTrue(update.body.readUtf8().contains("\"displayName\":\"Misha\""))
    }

    @Test
    fun serverErrors_becomeReadableMessages() {
        answer("""{"error":{"code":400,"message":"EMAIL_EXISTS"}}""", 400)
        assertTrue(failure { repository().signUp("a@b.co", "secret1", "") }.message!!.contains("уже зарегистрирована"))

        answer("""{"error":{"code":400,"message":"INVALID_LOGIN_CREDENTIALS"}}""", 400)
        assertTrue(failure { repository().signIn("a@b.co", "wrong11") }.message!!.contains("Неверная"))

        answer("""{"error":{"code":400,"message":"WEAK_PASSWORD : Password should be at least 6 characters"}}""", 400)
        assertTrue(failure { repository().signUp("a@b.co", "123456", "") }.message!!.contains("простой"))
    }

    @Test
    fun failedSignIn_leavesUserAsGuest() {
        answer("""{"error":{"message":"INVALID_PASSWORD"}}""", 400)
        val repo = repository()
        failure { repo.signIn("a@b.co", "wrong11") }
        assertNull(repo.session.value)
        assertNull(store.saved)
    }

    @Test
    fun noConnection_hasReadableMessage() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertTrue(failure { repository().signIn("a@b.co", "secret1") }.message!!.contains("соединения"))
    }

    @Test
    fun missingApiKey_explainsWhatToDo() {
        assertTrue(failure { repository(apiKey = "").signIn("a@b.co", "secret1") }.message!!.contains("AuthConfig"))
    }

    // Сессия переживает перезапуск: новый репозиторий над тем же хранилищем сразу вошёл.
    @Test
    fun sessionSurvivesRestart() = runBlocking {
        answer(authOk)
        repository().signIn("a@b.co", "secret1")
        assertEquals("u1", repository().session.value?.uid)
    }

    @Test
    fun signOut_clearsSessionAndStore() = runBlocking {
        answer(authOk)
        val repo = repository()
        repo.signIn("a@b.co", "secret1")
        repo.signOut()
        assertNull(repo.session.value)
        assertNull(store.saved)
    }

    @Test
    fun validToken_reusesFreshToken_withoutNetwork() = runBlocking {
        answer(authOk)
        val repo = repository()
        repo.signIn("a@b.co", "secret1")
        now += 60_000   // пропуск ещё действует
        assertEquals("T1", repo.validToken())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun validToken_refreshesExpiredToken() = runBlocking {
        answer(authOk)
        val repo = repository()
        repo.signIn("a@b.co", "secret1")
        answer("""{"id_token":"T2","refresh_token":"R2","expires_in":"3600","user_id":"u1"}""")
        now += 3_600_000   // пропуск истёк

        assertEquals("T2", repo.validToken())
        assertEquals("R2", store.saved?.refreshToken)
        server.takeRequest()
        val refresh = server.takeRequest()
        assertEquals("/token", refresh.requestUrl!!.encodedPath)
        assertTrue(refresh.body.readUtf8().contains("refresh_token=R1"))
    }

    @Test
    fun rejectedRefresh_signsUser_out() = runBlocking {
        answer(authOk)
        val repo = repository()
        repo.signIn("a@b.co", "secret1")
        answer("""{"error":{"message":"TOKEN_EXPIRED"}}""", 400)
        now += 3_600_000

        failure { repo.validToken() }
        assertNull(repo.session.value)
    }

    // Нет связи при обновлении пропуска: пользователь остаётся в аккаунте (сессия не сбрасывается).
    @Test
    fun refreshWithoutConnection_keepsSession() = runBlocking {
        answer(authOk)
        val repo = repository()
        repo.signIn("a@b.co", "secret1")
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        now += 3_600_000

        failure { repo.validToken() }
        assertNotNull(repo.session.value)
    }

    @Test
    fun getProfile_readsRemoteUser() = runBlocking {
        answer(authOk)
        val repo = repository()
        repo.signIn("a@b.co", "secret1")
        answer("""{"users":[{"localId":"u1","email":"a@b.co","displayName":"Misha","createdAt":"1700000000000","extra":1}]}""")

        val profile = repo.getProfile()
        assertEquals("Misha", profile.displayName)
        assertEquals(1_700_000_000_000L, profile.createdAt)
    }

    @Test
    fun getProfile_asGuest_isRefused() {
        assertFalse(failure { repository().getProfile() }.rejected)
    }
}
