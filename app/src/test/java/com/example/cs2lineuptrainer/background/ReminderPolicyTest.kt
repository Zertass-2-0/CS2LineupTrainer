package com.example.cs2lineuptrainer.background

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPolicyTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day

    @Test
    fun recentTraining_noReminder() {
        assertFalse(shouldRemind(now, lastTrainedAt = now - day, lastRemindedAt = 0L))
    }

    @Test
    fun trainedLongAgo_remind() {
        assertTrue(shouldRemind(now, lastTrainedAt = now - 3 * day, lastRemindedAt = 0L))
    }

    @Test
    fun exactlyAtThreshold_remind() {
        assertTrue(shouldRemind(now, lastTrainedAt = now - REMIND_AFTER_MS, lastRemindedAt = 0L))
    }

    // Уже напоминали недавно: не спамим, даже если тренировки давно не было.
    @Test
    fun recentlyReminded_noReminder() {
        assertFalse(shouldRemind(now, lastTrainedAt = now - 10 * day, lastRemindedAt = now - day))
    }

    @Test
    fun neverTrained_remindOnce_thenWaitInterval() {
        assertTrue(shouldRemind(now, lastTrainedAt = null, lastRemindedAt = 0L))
        assertFalse(shouldRemind(now, lastTrainedAt = null, lastRemindedAt = now - day))
        assertTrue(shouldRemind(now, lastTrainedAt = null, lastRemindedAt = now - 3 * day))
    }
}
