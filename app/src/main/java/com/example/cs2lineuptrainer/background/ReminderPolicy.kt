package com.example.cs2lineuptrainer.background

const val REMIND_AFTER_MS = 2L * 24 * 60 * 60 * 1000   // напоминаем, если не тренировались двое суток

// Нужно ли напомнить о тренировке (чистая функция). Отсчёт идёт от самого позднего из двух моментов:
// последней тренировки и последнего напоминания, поэтому напоминания не чаще раза в REMIND_AFTER_MS и не спамят.
// lastTrainedAt == null: тренировок ещё не было, отсчёт от начала времён, то есть напомнить можно сразу.
fun shouldRemind(now: Long, lastTrainedAt: Long?, lastRemindedAt: Long, afterMs: Long = REMIND_AFTER_MS): Boolean =
    now - maxOf(lastTrainedAt ?: 0L, lastRemindedAt) >= afterMs
