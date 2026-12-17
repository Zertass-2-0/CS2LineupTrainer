package com.example.cs2lineuptrainer.background

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.cs2lineuptrainer.CsApplication
import java.util.concurrent.TimeUnit

// Планирование фоновых задач (WorkManager). Задачи уникальные по имени: повторный вызов не плодит копии.
class BackgroundWork(context: Context) {
    private val manager = WorkManager.getInstance(context.applicationContext)

    // Синхронизация прогресса раз в 12 часов, только при наличии сети. Если не вышло, WorkManager повторит сам
    // с нарастающей паузой (backoff), не расходуя батарею на частые попытки.
    fun scheduleSync() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        manager.enqueueUniquePeriodicWork(SYNC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancelSync() {
        manager.cancelUniqueWork(SYNC)
    }

    // Проверка «давно не тренировались» раз в сутки. Не нужна сеть, но не будим телефон при разряженной батарее.
    fun scheduleReminder() {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        manager.enqueueUniquePeriodicWork(REMINDER, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancelReminder() {
        manager.cancelUniqueWork(REMINDER)
    }

    private companion object {
        const val SYNC = "progress_sync"
        const val REMINDER = "training_reminder"
    }
}

private const val MAX_SYNC_ATTEMPTS = 4

// Фоновая синхронизация прогресса с облаком. Вся логика в ProgressSync (она проверена тестами), воркер только запускает её.
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as CsApplication).container
        if (container.authRepository.session.value == null) return Result.success()   // гость: синхронизировать нечего
        return when {
            container.progressSync.sync() -> Result.success()
            runAttemptCount < MAX_SYNC_ATTEMPTS -> Result.retry()   // сбой сети или сервера: повторить позже
            else -> Result.failure()                                // сдаёмся до следующего планового запуска
        }
    }
}

// Напоминание о тренировке: если вошедший пользователь включил напоминания и давно не тренировался, показывает уведомление.
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as CsApplication).container
        val reminders = container.reminders
        if (!reminders.enabled.value || container.authRepository.session.value == null) return Result.success()

        val now = System.currentTimeMillis()
        if (shouldRemind(now, container.interestRepository.lastTrainedAt(), reminders.lastRemindedAt()) &&
            container.notifier.canNotify()
        ) {
            container.notifier.notifyReminder()
            reminders.markReminded(now)
        }
        return Result.success()
    }
}
