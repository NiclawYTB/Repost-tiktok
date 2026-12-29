package com.reposttiktok.core.link

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class TikTokLinkResolverTest {
    @Test fun extractsVideoIdAndReturnsProviderMedia() = runBlocking {
        val resolver = TikTokLinkResolver(listOf { url, id ->
            assertTrue(url.startsWith("https://www.tiktok.com/"))
            assertEquals("1234567890123456789", id)
            ProviderResult.Available("https://cdn.example/video.mp4", "clip")
        })
        val result = resolver.resolve("https://www.tiktok.com/@demo/video/1234567890123456789")
        assertTrue(result is Resolution.Ready)
        assertEquals("clip", (result as Resolution.Ready).displayName)
    }
    @Test fun rejectsNonTikTokLinksBeforeProviderCall() = runBlocking {
        var called = false
        val resolver = TikTokLinkResolver(listOf { _, _ -> called = true; ProviderResult.NotAvailable })
        assertEquals(Resolution.Failure(FailureReason.INVALID_LINK), resolver.resolve("https://example.com/video/123456"))
        assertFalse(called)
    }
    @Test fun rejectsTikTokProfileWithoutVideoId() = runBlocking {
        assertEquals(Resolution.Failure(FailureReason.NOT_A_VIDEO_LINK), TikTokLinkResolver().resolve("https://www.tiktok.com/@demo"))
    }
    @Test fun rejectsInsecureMediaUrlFromProvider() = runBlocking {
        val resolver = TikTokLinkResolver(listOf { _, _ -> ProviderResult.Available("http://cdn.example/video.mp4") })
        assertEquals(Resolution.Failure(FailureReason.NO_AUTHORIZED_SOURCE), resolver.resolve("https://www.tiktok.com/@demo/video/123456789"))
    }
    @Test fun providerCanReportLoginOrPrivateVideo() = runBlocking {
        val resolver = TikTokLinkResolver(listOf { _, _ -> ProviderResult.Rejected(FailureReason.AUTH_REQUIRED) })
        assertEquals(Resolution.Failure(FailureReason.AUTH_REQUIRED), resolver.resolve("https://www.tiktok.com/@demo/video/123456789"))
    }
}
