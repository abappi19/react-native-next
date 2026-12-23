package dev.axonpack.inlayer

import android.Manifest.permission.CAMERA
import android.Manifest.permission.RECORD_AUDIO
import android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE
import android.webkit.PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
import android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE
import dev.axonpack.inlayer.InlayerMediaPolicy.DENY
import dev.axonpack.inlayer.InlayerMediaPolicy.GRANT
import dev.axonpack.inlayer.InlayerMediaPolicy.PROMPT
import org.junit.Assert.assertEquals
import org.junit.Test

class InlayerMediaTest {
  private val app = "https://inlayer.localhost/"
  private val both = listOf(RESOURCE_VIDEO_CAPTURE, RESOURCE_AUDIO_CAPTURE)
  private val cameraOnly = { p: String -> p == CAMERA }

  private fun decide(policy: InlayerMediaPolicy, origin: String = app, resources: List<String> = both, held: (String) -> Boolean = cameraOnly) =
    InlayerMedia.decide(policy, origin, resources, held)

  @Test fun promptGrantsHeldAndAsksForTheRest() =
    assertEquals(InlayerMediaDecision(listOf(RESOURCE_VIDEO_CAPTURE), listOf(RECORD_AUDIO)), decide(PROMPT))

  @Test fun grantNeverAsks() =
    assertEquals(InlayerMediaDecision(listOf(RESOURCE_VIDEO_CAPTURE), emptyList()), decide(GRANT))

  @Test fun denyGrantsNothing() =
    assertEquals(InlayerMediaDecision(emptyList(), emptyList()), decide(DENY, held = { true }))

  @Test fun otherOriginsAreDenied() {
    assertEquals(InlayerMediaDecision(emptyList(), emptyList()), decide(GRANT, origin = "https://example.com/", held = { true }))
    assertEquals(InlayerMediaDecision(emptyList(), emptyList()), decide(PROMPT, origin = "https://inlayer.localhost.example.com/"))
  }

  @Test fun otherResourcesAreDenied() =
    assertEquals(InlayerMediaDecision(emptyList(), emptyList()), decide(GRANT, resources = listOf(RESOURCE_PROTECTED_MEDIA_ID), held = { true }))
}
