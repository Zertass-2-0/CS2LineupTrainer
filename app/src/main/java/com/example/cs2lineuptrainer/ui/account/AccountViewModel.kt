package com.example.cs2lineuptrainer.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cs2lineuptrainer.CsApplication
import com.example.cs2lineuptrainer.data.auth.AuthException
import com.example.cs2lineuptrainer.data.auth.AuthRepository
import com.example.cs2lineuptrainer.data.auth.AuthSession
import com.example.cs2lineuptrainer.data.auth.UserProfile
import com.example.cs2lineuptrainer.data.cloud.ProgressSyncer
import com.example.cs2lineuptrainer.data.cloud.SyncStatus
import com.example.cs2lineuptrainer.background.Notifier
import com.example.cs2lineuptrainer.background.Reminders
import com.example.cs2lineuptrainer.data.LineupRepository
import com.example.cs2lineuptrainer.data.interest.InterestRepository
import com.example.cs2lineuptrainer.domain.GrenadeType
import kotlinx.coroutines.flow.map
import com.example.cs2lineuptrainer.domain.validateEmail
import com.example.cs2lineuptrainer.domain.validateName
import com.example.cs2lineuptrainer.domain.validatePassword
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Форма входа или регистрации. Поля лежат во ViewModel, поэтому не теряются при повороте экрана.
data class AuthFormState(
    val signUp: Boolean = false,
    val email: String = "",
    val password: String = "",
    val name: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val nameError: String? = null,
    val submitting: Boolean = false,
    val error: String? = null,   // ошибка от сервера (почта занята, неверный пароль, нет сети)
)

// Профиль грузится из сети: три состояния, как у остальных удалённых данных.
sealed interface ProfileState {
    data object Loading : ProfileState
    data class Success(val profile: UserProfile) : ProfileState
    data class Error(val message: String) : ProfileState
}

// session == null: гость, показываем форму. Иначе показываем профиль.
data class AccountUiState(
    val session: AuthSession? = null,
    val form: AuthFormState = AuthFormState(),
    val profile: ProfileState = ProfileState.Loading,
    val sync: SyncStatus = SyncStatus.Idle,
    val interests: InterestsUi = InterestsUi(),
    val remindersEnabled: Boolean = false,
)

// Строка статистики для экрана: понятная подпись и число.
data class InterestLine(val label: String, val count: Int)

// Личная статистика: сколько всего событий и разбивка по картам и типам гранат (по убыванию).
data class InterestsUi(
    val total: Int = 0,
    val maps: List<InterestLine> = emptyList(),
    val grenades: List<InterestLine> = emptyList(),
)

class AccountViewModel(
    private val auth: AuthRepository,
    private val syncer: ProgressSyncer,
    private val interestRepository: InterestRepository,
    private val lineupRepository: LineupRepository,
    private val reminders: Reminders,
    private val notifier: Notifier,
) : ViewModel() {

    private val form = MutableStateFlow(AuthFormState())
    private val profile = MutableStateFlow<ProfileState>(ProfileState.Loading)

    // id карты и тип гранаты из базы превращаем в подписи для экрана. Неизвестное значение показываем как есть.
    private val interests = interestRepository.observe().map { stats ->
        val mapNames = lineupRepository.getMaps().associate { it.id to it.name }
        InterestsUi(
            total = stats.total,
            maps = stats.maps.map { InterestLine(mapNames[it.key] ?: it.key, it.count) },
            grenades = stats.grenades.map { share ->
                InterestLine(GrenadeType.entries.firstOrNull { it.name == share.key }?.label ?: share.key, share.count)
            },
        )
    }

    // Статистика и настройка напоминаний объединены в одну пару, потому что combine принимает не больше пяти потоков.
    private val extras = combine(interests, reminders.enabled) { interests, remindersEnabled -> interests to remindersEnabled }

    val state: StateFlow<AccountUiState> = combine(auth.session, form, profile, syncer.status, extras) { session, form, profile, sync, extras ->
        AccountUiState(session, form, profile, sync, extras.first, extras.second)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AccountUiState(auth.session.value))

    init {
        // Профиль загружается каждый раз, когда появляется сессия (вход, или приложение открыли уже вошедшим).
        viewModelScope.launch {
            var lastUid: String? = null
            auth.session.collect { session ->
                if (session == null) {
                    lastUid = null
                    profile.value = ProfileState.Loading
                } else if (session.uid != lastUid) {
                    lastUid = session.uid
                    loadProfile()
                }
            }
        }
    }

    fun onModeChanged(signUp: Boolean) {
        // Почта и пароль остаются, ошибки сбрасываются: они относились к другому режиму.
        form.update { it.copy(signUp = signUp, emailError = null, passwordError = null, nameError = null, error = null) }
    }

    fun onEmailChanged(value: String) = form.update { it.copy(email = value, emailError = null, error = null) }
    fun onPasswordChanged(value: String) = form.update { it.copy(password = value, passwordError = null, error = null) }
    fun onNameChanged(value: String) = form.update { it.copy(name = value, nameError = null, error = null) }

    fun onSubmit() {
        val current = form.value
        if (current.submitting) return

        // Сначала проверяем поля у себя: лишний запрос в сеть не нужен, если почта без «@».
        val emailError = validateEmail(current.email)
        val passwordError = validatePassword(current.password)
        val nameError = if (current.signUp) validateName(current.name) else null
        if (emailError != null || passwordError != null || nameError != null) {
            form.update { it.copy(emailError = emailError, passwordError = passwordError, nameError = nameError) }
            return
        }

        form.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            try {
                if (current.signUp) auth.signUp(current.email, current.password, current.name)
                else auth.signIn(current.email, current.password)
                form.value = AuthFormState()   // успех: форма очищается (пароль не держим), экран переключится на профиль
            } catch (e: AuthException) {
                form.update { it.copy(submitting = false, error = e.message) }
            }
        }
    }

    fun onRetryProfile() {
        viewModelScope.launch { loadProfile() }
    }

    // Кнопка «Синхронизировать»: результат виден в state.sync.
    fun onSyncNow() {
        viewModelScope.launch { syncer.sync() }
    }

    // «Очистить статистику»: удаляет события текущего пользователя, карточка обновится сама через Flow.
    fun onClearInterests() {
        viewModelScope.launch { interestRepository.clear() }
    }

    // Переключатель «Напоминать о тренировках». Разрешение на уведомления запрашивает экран, сюда приходит уже результат.
    fun onRemindersChanged(enabled: Boolean) {
        reminders.setEnabled(enabled)
    }

    // Для проверки: показать уведомление сразу, не дожидаясь суток.
    fun onTestNotification() {
        notifier.notifyReminder()
    }

    fun onSignOut() {
        auth.signOut()
    }

    private suspend fun loadProfile() {
        profile.value = ProfileState.Loading
        profile.value = try {
            ProfileState.Success(auth.getProfile())
        } catch (e: AuthException) {
            ProfileState.Error(e.message ?: "Не удалось загрузить профиль")
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CsApplication
                AccountViewModel(
                    app.container.authRepository,
                    app.container.progressSync,
                    app.container.interestRepository,
                    app.container.lineupRepository,
                    app.container.reminders,
                    app.container.notifier,
                )
            }
        }
    }
}
