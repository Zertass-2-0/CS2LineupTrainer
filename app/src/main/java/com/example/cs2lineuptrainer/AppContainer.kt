package com.example.cs2lineuptrainer

import android.content.Context
import com.example.cs2lineuptrainer.background.AndroidNotifier
import com.example.cs2lineuptrainer.background.BackgroundWork
import com.example.cs2lineuptrainer.background.Notifier
import com.example.cs2lineuptrainer.background.PrefsReminders
import com.example.cs2lineuptrainer.background.Reminders
import com.example.cs2lineuptrainer.data.LineupRepository
import com.example.cs2lineuptrainer.data.MapSelection
import com.example.cs2lineuptrainer.data.ProgressRepository
import com.example.cs2lineuptrainer.data.RoomProgressRepository
import com.example.cs2lineuptrainer.data.auth.AuthConfig
import com.example.cs2lineuptrainer.data.auth.AuthRepository
import com.example.cs2lineuptrainer.data.auth.FirebaseAuthRepository
import com.example.cs2lineuptrainer.data.auth.PrefsSessionStore
import com.example.cs2lineuptrainer.data.auth.createIdentityApi
import com.example.cs2lineuptrainer.data.cloud.FirebaseProgressSource
import com.example.cs2lineuptrainer.data.cloud.ProgressSync
import com.example.cs2lineuptrainer.data.cloud.ProgressSyncer
import com.example.cs2lineuptrainer.data.community.CommunityConfig
import com.example.cs2lineuptrainer.data.community.CommunityRepository
import com.example.cs2lineuptrainer.data.community.OfflineFirstCommunityRepository
import com.example.cs2lineuptrainer.data.community.RemoteCommunityDataSource
import com.example.cs2lineuptrainer.data.interest.InterestRepository
import com.example.cs2lineuptrainer.data.interest.RoomInterestRepository
import com.example.cs2lineuptrainer.data.local.AppDatabase
import com.example.cs2lineuptrainer.ui.LineupRequests
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.debounce

// Ручной контейнер зависимостей: держит репозитории как синглтоны на всё время жизни приложения.
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class AppContainer(context: Context) {
    // Одна база на всё приложение (Room). Её таблицы читают оба репозитория ниже.
    private val database = AppDatabase.create(context)

    // Живёт столько же, сколько процесс: на нём работают подписки репозиториев на базу.
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val lineupRepository = LineupRepository()

    // Выбранная карта (общая для всех экранов). Сначала выбрана первая карта списка.
    val mapSelection = MapSelection(lineupRepository.getMaps().first().id)

    // Запросы между экранами (например, «открыть лайнап из статистики в Поиске»).
    val lineupRequests = LineupRequests()

    // Прогресс тренировки хранится в базе и переживает перезапуск приложения.
    val progressRepository: ProgressRepository = RoomProgressRepository(database.progressDao(), appScope)

    // Комьюнити-лайнапы: Firebase (сеть) обновляет кэш в Room, экран читает из Room. Экранам виден только интерфейс.
    val communityRepository: CommunityRepository = OfflineFirstCommunityRepository(
        remote = RemoteCommunityDataSource(CommunityConfig.DATABASE_URL),
        dao = database.communityDao(),
    )

    // Аккаунт: вход через Firebase Authentication, сессия хранится в закрытых настройках приложения.
    val authRepository: AuthRepository = FirebaseAuthRepository(
        api = createIdentityApi(),
        store = PrefsSessionStore(context),
        apiKey = AuthConfig.WEB_API_KEY,
    )

    // Личная статистика интересов (карты и гранаты, которыми интересуется вошедший пользователь).
    val interestRepository: InterestRepository = RoomInterestRepository(database.interestDao(), authRepository)

    // Облачный прогресс для вошедших: слияние с Firebase (users/{uid}/progress).
    val progressSync: ProgressSyncer = ProgressSync(
        auth = authRepository,
        local = progressRepository,
        remote = FirebaseProgressSource(CommunityConfig.DATABASE_URL),
    )

    // Фоновые задачи (WorkManager), настройка напоминаний и показ уведомлений.
    private val backgroundWork = BackgroundWork(context)
    val reminders: Reminders = PrefsReminders(context, backgroundWork)
    val notifier: Notifier = AndroidNotifier(context)

    init {
        // Вход (или запуск приложения уже вошедшим): подтягиваем облако и сливаем с телефоном.
        // Выход: локальный прогресс стирается, чтобы следующий человек на этом телефоне не увидел чужой (он остаётся в облаке).
        appScope.launch {
            var wasSignedIn = false
            authRepository.session.map { it != null }.distinctUntilChanged().collect { signedIn ->
                if (signedIn) {
                    backgroundWork.scheduleSync()
                    if (reminders.enabled.value) backgroundWork.scheduleReminder()
                    progressSync.sync()
                } else {
                    backgroundWork.cancelSync()
                    backgroundWork.cancelReminder()
                    if (wasSignedIn) progressRepository.resetAll()
                }
                wasSignedIn = signedIn
            }
        }
        // Пока пользователь вошёл: изменения прогресса уходят в облако не чаще раза в несколько секунд.
        appScope.launch {
            authRepository.session.map { it?.uid }.distinctUntilChanged().flatMapLatest { uid ->
                if (uid == null) emptyFlow<Any>() else progressRepository.progress.drop(1).debounce(SYNC_DEBOUNCE_MS)
            }.collect { progressSync.syncIfChanged() }
        }
    }

    private companion object {
        const val SYNC_DEBOUNCE_MS = 3_000L
    }
}
