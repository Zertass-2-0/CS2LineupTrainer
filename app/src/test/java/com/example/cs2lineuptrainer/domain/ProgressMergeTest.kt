package com.example.cs2lineuptrainer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressMergeTest {

    private fun p(id: String, streak: Int = 0, learned: Boolean = false) = LineupProgress(id, streak, 0, learned)

    @Test
    fun onlyLocal_isKept_andOnlyRemote_isKept() {
        val merged = mergeProgress(mapOf("a" to p("a", 1)), mapOf("b" to p("b", 2)))
        assertEquals(setOf("a", "b"), merged.keys)
    }

    @Test
    fun learnedWinsOverNotLearned_inBothDirections() {
        val learned = p("a", 3, learned = true)
        val fresh = p("a", 2)
        assertEquals(learned, mergeProgress(mapOf("a" to learned), mapOf("a" to fresh))["a"])
        assertEquals(learned, mergeProgress(mapOf("a" to fresh), mapOf("a" to learned))["a"])
    }

    @Test
    fun longerStreakWins_whenLearnedMatches() {
        assertEquals(p("a", 2), mergeProgress(mapOf("a" to p("a", 2)), mapOf("a" to p("a", 1)))["a"])
        assertEquals(p("a", 2), mergeProgress(mapOf("a" to p("a", 1)), mapOf("a" to p("a", 2)))["a"])
    }

    @Test
    fun tie_takesRemote() {
        val local = LineupProgress("a", 1, 1, false)
        val remote = LineupProgress("a", 1, 0, false)
        assertEquals(remote, mergeProgress(mapOf("a" to local), mapOf("a" to remote))["a"])
    }

    @Test
    fun emptyInputs() {
        assertEquals(emptyMap<String, LineupProgress>(), mergeProgress(emptyMap(), emptyMap()))
    }
}
