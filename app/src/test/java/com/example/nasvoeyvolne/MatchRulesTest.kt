package com.example.nasvoeyvolne

import org.junit.Assert.*
import org.junit.Test

class MatchRulesTest {
    private val profile = Profile("a", "А", 25, "Книги", "Переписка", "Кафе", true)

    @Test fun chatRequiresMutualInterest() {
        assertFalse(MatchRules.canOpenChat(profile, emptySet()))
        assertTrue(MatchRules.canOpenChat(profile, setOf("a")))
        assertFalse(MatchRules.canOpenChat(profile.copy(likesYou = false), setOf("a")))
    }

    @Test fun repeatedLikeDoesNotDuplicate() {
        assertEquals(setOf("a"), MatchRules.like(MatchRules.like(emptySet(), "a"), "a"))
    }
}
