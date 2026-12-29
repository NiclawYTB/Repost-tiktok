package dev.reposttiktok.overlay

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokUrlValidatorTest {
    @Test fun acceptsHttpsTikTokVideoAndShortLinks() {
        assertTrue(TikTokUrlValidator.isValid("https://www.tiktok.com/@creator/video/123"))
        assertTrue(TikTokUrlValidator.isValid("https://vm.tiktok.com/abc123/"))
    }

    @Test fun rejectsEmptyHttpAndUnrelatedHosts() {
        assertFalse(TikTokUrlValidator.isValid(""))
        assertFalse(TikTokUrlValidator.isValid("http://www.tiktok.com/@creator/video/123"))
        assertFalse(TikTokUrlValidator.isValid("https://example.com/video"))
        assertFalse(TikTokUrlValidator.isValid("javascript:alert(1)"))
    }
}
