package com.example.cs2lineuptrainer.background

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Настройка «напоминать о тренировках»: хранится в приложении и включает или выключает фоновую задачу.
interface Reminders {
    val enabled: StateFlow<Boolean>
    fun setEnabled(value: Boolean)
    fun lastRemindedAt(): Long
    fun markReminded(at: Long)
}

class PrefsReminders(context: Context, private val work: BackgroundWork) : Reminders {
    private val prefs = context.applicationContext.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val _enabled = MutableStateFlow(prefs.getBoolean("enabled", false))
    override val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    override fun setEnabled(value: Boolean) {
        prefs.edit().putBoolean("enabled", value).apply()
        _enabled.value = value
        if (value) work.scheduleReminder() else work.cancelReminder()
    }

    override fun lastRemindedAt() = prefs.getLong("lastRemindedAt", 0L)
    override fun markReminded(at: Long) = prefs.edit().putLong("lastRemindedAt", at).apply()
}
