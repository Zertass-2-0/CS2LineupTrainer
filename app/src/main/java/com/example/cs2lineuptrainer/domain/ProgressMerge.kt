package com.example.cs2lineuptrainer.domain

// Слияние прогресса телефона и облака (чистая функция). Для каждого лайнапа остаётся более «продвинутая» запись:
// 1) выученный важнее невыученного; 2) при равенстве побеждает бо́льшая серия верных ответов; 3) иначе берём облачную.
// Так прогресс не теряется ни в одну сторону: гость потренировался до входа, или пользователь занимался на другом телефоне.
fun mergeProgress(
    local: Map<String, LineupProgress>,
    remote: Map<String, LineupProgress>,
): Map<String, LineupProgress> {
    val merged = remote.toMutableMap()
    for ((id, mine) in local) {
        val theirs = remote[id]
        merged[id] = if (theirs == null || isMoreAdvanced(mine, theirs)) mine else theirs
    }
    return merged
}

private fun isMoreAdvanced(a: LineupProgress, b: LineupProgress): Boolean = when {
    a.learned != b.learned -> a.learned
    else -> a.correctStreak > b.correctStreak
}
