package com.reposttiktok.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalMediaPolicyTest {
    private val policy = LocalMediaPolicy()
    private val valid = LocalVideoFacts("video/mp4", 10_000_000L, 30_000L, 1080, 1920)

    @Test fun acceptsSupportedVideoFacts() {
        assertEquals(Decision.Accepted, policy.validate(valid))
    }

    @Test fun acceptsExactSizeAndDurationBoundaries() {
        assertEquals(
            Decision.Accepted,
            policy.validate(valid.copy(sizeBytes = LocalMediaPolicy.DEFAULT_MAX_SIZE_BYTES,
                durationMs = LocalMediaPolicy.DEFAULT_MAX_DURATION_MS))
        )
    }

    @Test fun rejectsUnknownAndUnsupportedMime() {
        assertEquals(Reason.MIME_UNKNOWN, reason(valid.copy(mimeType = null)))
        assertEquals(Reason.UNSUPPORTED_FORMAT, reason(valid.copy(mimeType = "image/jpeg")))
        assertEquals(Reason.UNSUPPORTED_FORMAT, reason(valid.copy(mimeType = "video/mp4.exe")))
    }

    @Test fun mimeParametersAreIgnoredButTypeIsNormalized() {
        assertEquals(Decision.Accepted, policy.validate(valid.copy(mimeType = " VIDEO/MP4 ; codecs=avc1 ")))
    }

    @Test fun rejectsUnknownEmptyAndOversizedFiles() {
        assertEquals(Reason.SIZE_UNKNOWN, reason(valid.copy(sizeBytes = null)))
        assertEquals(Reason.EMPTY_FILE, reason(valid.copy(sizeBytes = 0)))
        assertEquals(Reason.FILE_TOO_LARGE, reason(valid.copy(sizeBytes = LocalMediaPolicy.DEFAULT_MAX_SIZE_BYTES + 1)))
    }

    @Test fun rejectsInvalidAndOverlongDuration() {
        assertEquals(Reason.INVALID_DURATION, reason(valid.copy(durationMs = null)))
        assertEquals(Reason.INVALID_DURATION, reason(valid.copy(durationMs = 0)))
        assertEquals(Reason.VIDEO_TOO_LONG, reason(valid.copy(durationMs = LocalMediaPolicy.DEFAULT_MAX_DURATION_MS + 1)))
    }

    @Test fun rejectsMissingOrInvalidDimensions() {
        assertEquals(Reason.INVALID_DIMENSIONS, reason(valid.copy(width = null)))
        assertEquals(Reason.INVALID_DIMENSIONS, reason(valid.copy(width = 0)))
        assertEquals(Reason.INVALID_DIMENSIONS, reason(valid.copy(height = -1)))
    }

    @Test fun customMimeAllowlistIsNormalizedAndBlankEntriesIgnored() {
        val custom = LocalMediaPolicy(allowedMimeTypes = setOf(" VIDEO/MP4 ", ""))
        assertEquals(Decision.Accepted, custom.validate(valid))
    }

    @Test fun invalidConfigurationIsRejected() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { LocalMediaPolicy(maxSizeBytes = 0) }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { LocalMediaPolicy(allowedMimeTypes = setOf(" ")) }
    }

    @Test fun customLimitsCanBeUsed() {
        val stricter = LocalMediaPolicy(maxSizeBytes = 100, maxDurationMs = 1_000)
        assertTrue(stricter.validate(valid.copy(sizeBytes = 101)) is Decision.Rejected)
        assertTrue(stricter.validate(valid.copy(durationMs = 1_001)) is Decision.Rejected)
    }

    private fun reason(facts: LocalVideoFacts): Reason =
        (policy.validate(facts) as Decision.Rejected).reason
}
