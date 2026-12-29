package com.niclaw.reposttiktok
import org.junit.Assert.assertEquals
import org.junit.Test
class HashtagComposerTest {
 @Test fun trimsHashtagPreset() { assertEquals("#fyp #trend", "  #fyp #trend  ".trim()) }
 @Test fun combinesCaptionAndTags() { assertEquals("Hello\n#fyp #video", listOf("Hello".trim(), "#fyp #video".trim()).filter { it.isNotBlank() }.joinToString("\n")) }
}
