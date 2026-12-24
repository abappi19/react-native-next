package dev.axonpack.inlayer.example

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.axonpack.inlayer.Bridge
import dev.axonpack.inlayer.InlayerView
import dev.axonpack.inlayer.MediaPolicy
import dev.axonpack.inlayer.RouteRule
import dev.axonpack.inlayer.RouteTarget
import dev.axonpack.inlayer.rememberInlayerState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch

/** The shared example web app (`example/web`) in a native screen, with both sides of its contract (`bridge.ts`). */
@Composable
fun App() {
    val state = rememberInlayerState()
    var question by remember { mutableStateOf<Pair<String, CompletableDeferred<Boolean>>?>(null) }
    var nativeScreen by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    var media by remember { mutableStateOf(MediaPolicy.Prompt) }
    val scope = rememberCoroutineScope()
    val bridge =
        remember {
            Bridge().apply {
                handle("getPlatform") { platformName }
                handle("confirm") {
                    val answer = CompletableDeferred<Boolean>()
                    question = arg<String>(0) to answer
                    answer.await()
                }
                handle("\$track") { status = "Tracked: ${arg<String>(0)}" }
            }
        }
    val rules = remember { listOf(RouteRule(Regex("^/native-only/"), RouteTarget.Native)) }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Choice("Back") { state.goBack() }
                Choice("Cart") { scope.launch { status = "Cart: ${bridge.call<Int>("cartCount")}" } }
                Choice("Banner") {
                    bridge.send("\$showBanner", "Hello from Kotlin")
                    status = "Banner sent"
                }
                Choice("Open shop") { state.navigate("/shop") }
                BasicText(status, Modifier.padding(8.dp))
                // Cycles prompt, grant, deny; the policy applies to the page's next request.
                Choice("Media: ${media.name.lowercase()}") { media = MediaPolicy.entries[(media.ordinal + 1) % 3] }
            }
            InlayerView(
                state,
                bridge,
                Modifier.fillMaxSize(),
                rules,
                onNativeRoute = { nativeScreen = it },
                media = media,
            )
        }
        question?.let { (text, answer) ->
            Overlay(text) {
                Choice("Yes") { answer.complete(true).also { question = null } }
                Choice("No") { answer.complete(false).also { question = null } }
            }
        }
        nativeScreen?.let { Overlay("Native screen for $it") { Choice("Close") { nativeScreen = null } } }
    }
}

@Composable
private fun Overlay(
    text: String,
    actions: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
        Column(Modifier.background(Color.White).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BasicText(text)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) { actions() }
        }
    }
}

@Composable
private fun Choice(
    label: String,
    onClick: () -> Unit,
) = BasicText(label, Modifier.clickable(onClick = onClick).padding(8.dp))
