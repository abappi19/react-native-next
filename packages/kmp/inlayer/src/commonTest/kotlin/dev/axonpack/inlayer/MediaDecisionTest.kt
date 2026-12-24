package dev.axonpack.inlayer

import kotlin.test.Test
import kotlin.test.assertEquals

class MediaDecisionTest {
    private val app = "inlayer://localhost"
    private val both = listOf(Capture.Video, Capture.Audio)

    private fun grants(
        policy: MediaPolicy,
        origin: String = app,
        isMainFrame: Boolean = true,
        needed: List<Capture> = listOf(Capture.Video),
        held: Set<Capture> = emptySet(),
    ) = grantsMedia(policy, origin, isMainFrame, needed, { it in held }, app)

    @Test
    fun denyNeverGrants() {
        assertEquals(false, grants(MediaPolicy.Deny, held = both.toSet()))
    }

    @Test
    fun promptGrantsSoIosAsks() {
        assertEquals(true, grants(MediaPolicy.Prompt))
        assertEquals(true, grants(MediaPolicy.Prompt, needed = both))
    }

    @Test
    fun grantNeedsEveryCaptureHeld() {
        assertEquals(true, grants(MediaPolicy.Grant, held = setOf(Capture.Video)))
        assertEquals(false, grants(MediaPolicy.Grant))
        assertEquals(false, grants(MediaPolicy.Grant, needed = both, held = setOf(Capture.Video)))
        assertEquals(true, grants(MediaPolicy.Grant, needed = both, held = both.toSet()))
    }

    @Test
    fun onlyTheAppOriginInTheMainFrame() {
        assertEquals(false, grants(MediaPolicy.Prompt, isMainFrame = false))
        assertEquals(false, grants(MediaPolicy.Grant, isMainFrame = false, held = both.toSet()))
        assertEquals(false, grants(MediaPolicy.Prompt, origin = "https://example.com"))
        assertEquals(false, grants(MediaPolicy.Prompt, origin = "inlayer://localhost.evil.com"))
    }
}
