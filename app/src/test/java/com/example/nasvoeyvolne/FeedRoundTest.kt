package com.example.nasvoeyvolne

import org.junit.Assert.*
import org.junit.Test

class FeedRoundTest {
    @Test fun cropNeverShowsMargins() {
        for ((w, h) in listOf(1600 to 900, 900 to 1600, 900 to 1200)) {
            val moved = Crop().move(w, h, 9f, 10f, -10f)
            assertEquals(5f, moved.zoom)
            for (c in listOf(moved, moved.move(w, h, .01f, -10f, 10f))) {
                assertTrue(1f + 2 * kotlin.math.abs(c.x) <= w * c.scale(w, h) + .001f)
                assertTrue(1f + 2 * kotlin.math.abs(c.y) <= h * c.scale(w, h) * .75f + .001f)
            }
        }
    }

    @Test fun leftSkipsRightLikesAndShortSwipesCancel() {
        assertEquals(SwipeAction.SKIP, swipeAction(-72f, 72f, false))
        assertEquals(SwipeAction.LIKE, swipeAction(72f, 72f, false))
        for (delta in listOf(-71f, 0f, 71f)) {
            assertEquals(SwipeAction.NONE, swipeAction(delta, 72f, false))
        }
    }

    @Test fun swipesNeverChangeAnExistingLike() {
        assertEquals(SwipeAction.NEXT, swipeAction(-100f, 72f, true))
        assertEquals(SwipeAction.NEXT, swipeAction(100f, 72f, true))
        assertEquals(SwipeAction.NONE, swipeAction(30f, 72f, true))
    }

    private val liked = RemoteProfile("mira", "Mira", 25, "", "", "", likedByMe = true, matched = true)
    private val other = liked.copy(id = "friend", likedByMe = false, matched = false)
    private val profiles = listOf(liked, other)

    @Test fun everyProfileLikedCanBeReplayedRepeatedly() {
        val allLiked = profiles.map { it.copy(likedByMe = true) }
        var round = FeedRound()
        repeat(3) {
            assertEquals(allLiked, round.available(allLiked))
            allLiked.forEach { round = round.advance(it.id) }
            assertTrue(round.available(allLiked).isEmpty())
            assertFalse(round.canUndo)
            round = round.restart()
        }
    }

    @Test fun mixedPassRestoresBothProfilesAndClearsUndo() {
        val end = FeedRound().advance(liked.id).skip(other.id)
        assertTrue(end.available(profiles).isEmpty())
        assertEquals(listOf(other), end.undo().available(profiles))
        assertEquals(profiles, end.restart().available(profiles))
        assertFalse(end.restart().canUndo)
    }

    @Test fun allSkippedAndUndoAfterLike() {
        val skipped = FeedRound().skip(liked.id).skip(other.id)
        assertEquals(profiles, skipped.restart().available(profiles))
        val afterLike = skipped.undo().advance(other.id)
        assertEquals(listOf(liked), afterLike.undo().available(profiles))
    }
}
