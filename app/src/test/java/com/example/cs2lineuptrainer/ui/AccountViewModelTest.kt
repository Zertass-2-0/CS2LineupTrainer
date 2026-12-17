package com.example.cs2lineuptrainer.ui

import com.example.cs2lineuptrainer.data.auth.AuthException
import com.example.cs2lineuptrainer.data.auth.AuthRepository
import com.example.cs2lineuptrainer.data.auth.AuthSession
import com.example.cs2lineuptrainer.data.auth.UserProfile
import com.example.cs2lineuptrainer.data.cloud.ProgressSyncer
import com.example.cs2lineuptrainer.data.cloud.SyncStatus
import com.example.cs2lineuptrainer.background.Notifier
import com.example.cs2lineuptrainer.background.Reminders
import com.example.cs2lineuptrainer.data.LineupRepository
import com.example.cs2lineuptrainer.data.interest.InterestKind
import com.example.cs2lineuptrainer.data.interest.InterestRepository
import com.example.cs2lineuptrainer.data.interest.InterestShare
import com.example.cs2lineuptrainer.data.interest.InterestStats
import com.example.cs2lineuptrainer.domain.GrenadeType
import com.example.cs2lineuptrainer.domain.MapInfo
import kotlinx.coroutines.flow.Flow
import com.example.cs2lineuptrainer.ui.account.AccountViewModel
import com.example.cs2lineuptrainer.ui.account.ProfileState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class FakeAuth : AuthRepository {
        private val _session = MutableStateFlow<AuthSession?>(null)
        override val session: StateFlow<AuthSession?> = _session
        var failure: AuthException? = null
        var profileFailure: AuthException? = null
        var calls = 0

        private fun login(email: String) {
            calls++
            failure?.let { throw it }
            _session.value = AuthSession("u1", email, "T", "R", Long.MAX_VALUE)
        }

        override suspend fun signUp(email: String, password: String, displayName: String) = login(email)
        override suspend fun signIn(email: String, password: String) = login(email)
        override suspend fun getProfile(): UserProfile {
            profileFailure?.let { throw it }
            return UserProfile("u1", "a@b.co", "Misha", 1L)
        }
        override suspend fun validToken() = "T"
        override fun signOut() { _session.value = null }
    }

    private val auth = FakeAuth()
    private class FakeSyncer : ProgressSyncer {
        override val status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
        var calls = 0
        override suspend fun sync(): Boolean { calls++; status.value = SyncStatus.Done(1L); return true }
        override suspend fun syncIfChanged() = sync()
    }

    private val syncer = FakeSyncer()
    private val interests = FakeInterests()
    private val lineups = LineupRepository(maps = listOf(MapInfo("m1", "First", 0)), lineups = emptyList())
    private val reminders = FakeReminders()
    private val notifier = FakeNotifier()
    private fun viewModel() = AccountViewModel(auth, syncer, interests, lineups, reminders, notifier)

    private class FakeReminders : Reminders {
        override val enabled = MutableStateFlow(false)
        override fun setEnabled(value: Boolean) { enabled.value = value }
        override fun lastRemindedAt() = 0L
        override fun markReminded(at: Long) = Unit
    }

    private class FakeNotifier : Notifier {
        var reminders = 0
        override fun canNotify() = true
        override fun notifyLearned(count: Int) = Unit
        override fun notifyReminder() { reminders++ }
    }

    private class FakeInterests : InterestRepository {
        val stats = MutableStateFlow(InterestStats())
        var cleared = 0
        override suspend fun record(mapId: String, grenade: GrenadeType, kind: InterestKind, lineupId: String) = Unit
        override fun observe(): Flow<InterestStats> = stats
        override suspend fun lastTrainedAt(): Long? = null
        override suspend fun clear() { cleared++; stats.value = InterestStats() }
    }

    @Test
    fun startsAsGuest() {
        assertNull(viewModel().state.value.session)
    }

    @Test
    fun invalidFields_showErrorsAndDoNotCallServer() {
        val vm = viewModel()
        vm.onEmailChanged("not-an-email")
        vm.onPasswordChanged("123")
        vm.onSubmit()

        val form = vm.state.value.form
        assertNotNull(form.emailError)
        assertNotNull(form.passwordError)
        assertEquals(0, auth.calls)
    }

    @Test
    fun editingField_clearsItsError() {
        val vm = viewModel()
        vm.onSubmit()
        assertNotNull(vm.state.value.form.emailError)
        vm.onEmailChanged("a")
        assertNull(vm.state.value.form.emailError)
    }

    @Test
    fun signIn_success_loadsProfile_andClearsForm() {
        val vm = viewModel()
        vm.onEmailChanged("a@b.co")
        vm.onPasswordChanged("secret1")
        vm.onSubmit()

        val state = vm.state.value
        assertEquals("a@b.co", state.session?.email)
        assertEquals("", state.form.password)
        assertEquals("Misha", (state.profile as ProfileState.Success).profile.displayName)
    }

    @Test
    fun serverError_isShown_andFormStaysEditable() {
        auth.failure = AuthException("Неверная почта или пароль")
        val vm = viewModel()
        vm.onEmailChanged("a@b.co")
        vm.onPasswordChanged("secret1")
        vm.onSubmit()

        val form = vm.state.value.form
        assertEquals("Неверная почта или пароль", form.error)
        assertFalse(form.submitting)
        assertEquals("a@b.co", form.email)
        assertNull(vm.state.value.session)
    }

    @Test
    fun signUpMode_validatesName() {
        val vm = viewModel()
        vm.onModeChanged(true)
        vm.onEmailChanged("a@b.co")
        vm.onPasswordChanged("secret1")
        vm.onNameChanged("x".repeat(40))
        vm.onSubmit()
        assertNotNull(vm.state.value.form.nameError)
        assertEquals(0, auth.calls)
    }

    @Test
    fun profileFailure_showsErrorAndRetryWorks() {
        auth.profileFailure = AuthException("Нет соединения")
        val vm = viewModel()
        vm.onEmailChanged("a@b.co")
        vm.onPasswordChanged("secret1")
        vm.onSubmit()
        assertEquals(ProfileState.Error("Нет соединения"), vm.state.value.profile)

        auth.profileFailure = null
        vm.onRetryProfile()
        assertTrue(vm.state.value.profile is ProfileState.Success)
    }

    @Test
    fun signOut_returnsToGuest() {
        val vm = viewModel()
        vm.onEmailChanged("a@b.co")
        vm.onPasswordChanged("secret1")
        vm.onSubmit()
        vm.onSignOut()
        assertNull(vm.state.value.session)
    }

    @Test
    fun syncNow_runsSyncAndShowsStatus() {
        val vm = viewModel()
        vm.onSyncNow()
        assertEquals(1, syncer.calls)
        assertEquals(SyncStatus.Done(1L), vm.state.value.sync)
    }

    // Статистика показывает понятные названия, а не id и имена enum.
    @Test
    fun interests_areShownWithReadableNames_andCanBeCleared() {
        val vm = viewModel()
        interests.stats.value = InterestStats(
            total = 5,
            maps = listOf(InterestShare("m1", 4), InterestShare("unknown", 1)),
            grenades = listOf(InterestShare("SMOKE", 5)),
        )
        val ui = vm.state.value.interests
        assertEquals(5, ui.total)
        assertEquals(listOf("First", "unknown"), ui.maps.map { it.label })
        assertEquals("Smoke", ui.grenades.single().label)

        vm.onClearInterests()
        assertEquals(1, interests.cleared)
        assertEquals(0, vm.state.value.interests.total)
    }

    @Test
    fun remindersSwitch_isReflectedInState() {
        val vm = viewModel()
        assertFalse(vm.state.value.remindersEnabled)
        vm.onRemindersChanged(true)
        assertTrue(vm.state.value.remindersEnabled)
        vm.onRemindersChanged(false)
        assertFalse(vm.state.value.remindersEnabled)
    }

    @Test
    fun testNotification_isShown() {
        viewModel().onTestNotification()
        assertEquals(1, notifier.reminders)
    }
}
