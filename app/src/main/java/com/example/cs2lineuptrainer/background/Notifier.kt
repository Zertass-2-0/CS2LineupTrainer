package com.example.cs2lineuptrainer.background

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.cs2lineuptrainer.MainActivity

// Показ уведомлений. Остальное приложение знает только этот интерфейс, поэтому логику можно проверять без Android.
interface Notifier {
    // Есть ли разрешение показывать уведомления (на Android 13+ его выдаёт пользователь).
    fun canNotify(): Boolean

    fun notifyLearned(count: Int)
    fun notifyReminder()
}

// По умолчанию (в тестах): уведомлений нет.
object NoNotifier : Notifier {
    override fun canNotify() = false
    override fun notifyLearned(count: Int) = Unit
    override fun notifyReminder() = Unit
}

class AndroidNotifier(context: Context) : Notifier {
    private val context = context.applicationContext

    override fun canNotify(): Boolean {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        // Пользователь мог выключить уведомления приложения или канал в системных настройках.
        return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    override fun notifyLearned(count: Int) = show(
        id = LEARNED_ID,
        title = "Новые выученные лайнапы",
        text = if (count == 1) "Вы выучили ещё один лайнап. Так держать!" else "Вы выучили лайнапов: $count. Так держать!",
    )

    override fun notifyReminder() = show(
        id = REMINDER_ID,
        title = "Пора потренироваться",
        text = "Вы давно не тренировались. Пара вопросов, и лайнапы закрепятся.",
    )

    private fun show(id: Int, title: String, text: String) {
        if (!canNotify()) return
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)       // тап открывает приложение
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    companion object {
        const val CHANNEL_ID = "learning"
        private const val LEARNED_ID = 1
        private const val REMINDER_ID = 2

        // Канал уведомлений нужен с Android 8: в системных настройках пользователь управляет им отдельно. Создаётся при старте.
        fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val channel = NotificationChannel(CHANNEL_ID, "Обучение", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Напоминания о тренировке и новые выученные лайнапы"
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
