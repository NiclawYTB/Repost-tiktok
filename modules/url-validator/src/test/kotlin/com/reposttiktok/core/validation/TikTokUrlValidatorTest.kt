package com.reposttiktok.core.validation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokUrlValidatorTest {
    @Test fun acceptsTikTokHosts() {
        listOf("https://tiktok.com/@a/video/1","https://www.tiktok.com/@a/video/1","https://vm.tiktok.com/abc/","https://vt.tiktok.com/abc/")
            .forEach { assertTrue(it, TikTokUrlValidator.validate(it) is TikTokUrlValidator.Result.Valid) }
    }
    @Test fun rejectsLookalikes() {
        listOf("https://tiktok.com.evil.example/video","https://evil-tiktok.com/video","https://tiktok.com.example/video")
            .forEach { assertEquals(TikTokUrlValidator.Reason.HOST_NOT_ALLOWED,(TikTokUrlValidator.validate(it) as TikTokUrlValidator.Result.Invalid).reason) }
    }
    @Test fun rejectsHttpCredentialsAndUnexpectedPorts() {
        assertEquals(TikTokUrlValidator.Reason.HTTPS_REQUIRED,(TikTokUrlValidator.validate("http://tiktok.com/video") as TikTokUrlValidator.Result.Invalid).reason)
        assertEquals(TikTokUrlValidator.Reason.CREDENTIALS_NOT_ALLOWED,(TikTokUrlValidator.validate("https://u:p@tiktok.com/video") as TikTokUrlValidator.Result.Invalid).reason)
        assertEquals(TikTokUrlValidator.Reason.PORT_NOT_ALLOWED,(TikTokUrlValidator.validate("https://tiktok.com:8443/video") as TikTokUrlValidator.Result.Invalid).reason)
    }
    @Test fun rejectsEmptyLongAndControlInput() {
        assertEquals(TikTokUrlValidator.Reason.EMPTY,(TikTokUrlValidator.validate("  ") as TikTokUrlValidator.Result.Invalid).reason)
        assertEquals(TikTokUrlValidator.Reason.TOO_LONG,(TikTokUrlValidator.validate("https://tiktok.com/"+"x".repeat(2050)) as TikTokUrlValidator.Result.Invalid).reason)
        assertEquals(TikTokUrlValidator.Reason.CONTROL_CHARACTER,(TikTokUrlValidator.validate("https://tiktok.com/\nvideo") as TikTokUrlValidator.Result.Invalid).reason)
    }
    @Test fun keepsExistingPercentEncoding() {
        val url = "https://www.tiktok.com/@a/video/1?q=caf%C3%A9#t%20x"
        assertEquals(url, (TikTokUrlValidator.validate(url) as TikTokUrlValidator.Result.Valid).normalized)
    }
    @Test fun normalizesCase() {
        val r=TikTokUrlValidator.validate("HTTPS://WWW.TIKTOK.COM/@a/video/1")
        assertTrue(r is TikTokUrlValidator.Result.Valid)
        assertEquals("https://www.tiktok.com/@a/video/1",(r as TikTokUrlValidator.Result.Valid).normalized)
    }
}
