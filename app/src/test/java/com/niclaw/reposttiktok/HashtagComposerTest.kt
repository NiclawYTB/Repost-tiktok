package com.niclaw.reposttiktok

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HashtagComposerTest {
    private fun compose(caption: String, tags: String): String =
        listOf(caption.trim(), tags.trim()).filter { it.isNotBlank() }.joinToString("\n")

    @Test fun trimsHashtagPreset() { assertEquals("#fyp #trend", "  #fyp #trend  ".trim()) }
    @Test fun combinesCaptionAndTags() { assertEquals("Hello\n#fyp #video", compose(" Hello ", " #fyp #video ")) }
    @Test fun omitsEmptyCaption() { assertEquals("#fyp", compose("", "#fyp")) }
    @Test fun emptyDraftProducesEmptyText() { assertTrue(compose("", "").isEmpty()) }
}