package com.niclaw.reposttiktok.core.caption

import com.niclaw.reposttiktok.core.model.Hashtag
import org.junit.Assert.*
import org.junit.Test

class HashtagComposerTest {
    @Test fun normalizesLeadingHashAndWhitespace() {
        assertEquals("#bonjour", HashtagComposer.normalize("  ##bonjour ".removePrefix("#")))
        assertNull(HashtagComposer.normalize("tag avec espace"))
        assertNull(HashtagComposer.normalize(""))
    }

    @Test fun removesDuplicatesCaseInsensitively() {
        assertEquals(listOf("#FYP", "#chat"), HashtagComposer.unique(listOf("#FYP", "fyp", "#chat", "##chat")))
    }

    @Test fun composeAddsEnabledTagsOnlyAndAvoidsCaptionDuplicates() {
        val result = HashtagComposer.compose("Ma vidéo #fun", listOf(Hashtag("#fun"), Hashtag("#fyp"), Hashtag("#skip", false)))
        assertEquals("Ma vidéo #fun\n\n#fyp", result)
    }

    @Test fun composeWorksWithBlankCaption() {
        assertEquals("#tag", HashtagComposer.compose("", listOf(Hashtag("tag"))))
    }
}
