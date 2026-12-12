package com.example.nasvoeyvolne

// The current pass through the deck is independent of server-side likes.
internal data class FeedRound(
    private val viewed: Set<String> = emptySet(),
    private val skipped: List<String> = emptyList()
) {
    val canUndo get() = skipped.isNotEmpty()

    fun available(profiles: List<RemoteProfile>) = profiles.filterNot { it.id in viewed }
        .sortedBy { when (it.id) { "mira" -> 0; "alex" -> 1; "sasha" -> 2; else -> 3 } }

    fun advance(id: String) = copy(viewed = viewed + id)
    fun skip(id: String) = FeedRound(viewed + id, skipped + id)
    fun restore(id: String) = FeedRound(viewed - id, skipped - id)
    fun undo() = skipped.lastOrNull()?.let { restore(it) } ?: this
    fun restart() = FeedRound()
}
