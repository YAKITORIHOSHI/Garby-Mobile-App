package com.thesis.garby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thesis.garby.ui.ContactSupportButton
import com.thesis.garby.ui.glass.Backdrop
import com.thesis.garby.ui.glass.GlassButton
import com.thesis.garby.ui.glass.GlassButtonStyle
import com.thesis.garby.ui.glass.GlassPanel
import com.thesis.garby.ui.glass.GlassScaffold
import com.thesis.garby.ui.glass.GlassShapes
import com.thesis.garby.ui.glass.IconOrb
import com.thesis.garby.ui.glass.LogoBadge
import com.thesis.garby.ui.glass.widthCap
import com.thesis.garby.ui.theme.GarbyColors
import com.thesis.garby.ui.theme.GarbyTheme
import com.thesis.garby.update.UpdateState
import java.io.File

/**
 * Every start passes here: the check for a new version, then the day's login. With both done the
 * app goes on to Home by itself (MainActivity), so this page needs one press a day at most.
 */
@Composable
fun StartScreen(
    loggedIn: Boolean,
    isAuthenticating: Boolean,
    errorMessage: String?,
    internetAvailable: Boolean,
    update: UpdateState,
    onStart: () -> Unit,
    onInstall: (File) -> Unit,
    onSkipUpdate: () -> Unit
) {
    GlassScaffold(backdrop = Backdrop.Deep) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                modifier = Modifier
                    .widthCap()
                    .fillMaxSize()
            ) {
                item(key = "welcome") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(12.dp))
                        LogoBadge(size = 136.dp, ring = 4.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "GARBY",
                            style = MaterialTheme.typography.displaySmall,
                            color = GarbyColors.TextPrimary,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            "Your trash robot",
                            style = MaterialTheme.typography.titleMedium,
                            color = GarbyColors.Rose
                        )
                    }
                }

                item(key = "features") {
                    GlassPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        shape = GlassShapes.Hero,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Feature(
                            icon = Icons.Rounded.Delete,
                            title = "Is the bin full?",
                            text = "See how full and how heavy the bin is."
                        )
                        Feature(
                            icon = Icons.Rounded.Route,
                            title = "Where is GARBY?",
                            text = "Watch it drive along the hallway."
                        )
                        Feature(
                            icon = Icons.Rounded.TouchApp,
                            title = "Send it or stop it",
                            text = "Go, Return and the red STOP button."
                        )
                    }
                }

                item(key = "connect") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        StartStatusPanel(startStatus(loggedIn, isAuthenticating, errorMessage, internetAvailable, update))
                        Spacer(Modifier.height(14.dp))
                        when (update) {
                            is UpdateState.Ready -> GlassButton(
                                text = "Install the new version",
                                onClick = { onInstall(update.apk) },
                                icon = Icons.Rounded.SystemUpdate,
                                modifier = Modifier.fillMaxWidth()
                            )
                            is UpdateState.Refused -> GlassButton(
                                text = "Go on without it",
                                onClick = onSkipUpdate,
                                modifier = Modifier.fillMaxWidth()
                            )
                            else -> GlassButton(
                                text = when {
                                    !internetAvailable -> "No internet"
                                    loggedIn || isAuthenticating -> "Starting…"
                                    else -> "Start Garby"
                                },
                                onClick = onStart,
                                enabled = internetAvailable,
                                loading = internetAvailable && (loggedIn || isAuthenticating),
                                icon = Icons.AutoMirrored.Rounded.Login,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (update is UpdateState.Downloading || update is UpdateState.Ready) {
                            Spacer(Modifier.height(10.dp))
                            GlassButton(
                                text = "Not now",
                                onClick = onSkipUpdate,
                                style = GlassButtonStyle.Secondary,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        ContactSupportButton(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

internal enum class StartStatusKind { Working, Fine, Problem, Offline }

internal data class StartStatus(val kind: StartStatusKind, val text: String, val percent: Int? = null)

/** The one line above the button. What stops the person comes before what the app is doing. */
internal fun startStatus(
    loggedIn: Boolean,
    isAuthenticating: Boolean,
    errorMessage: String?,
    internetAvailable: Boolean,
    update: UpdateState
): StartStatus = when {
    !internetAvailable -> StartStatus(StartStatusKind.Offline,
        "No internet. Turn on Wi-Fi or mobile data; GARBY goes on by itself.")
    update is UpdateState.Refused -> StartStatus(StartStatusKind.Problem, update.message)
    update is UpdateState.Ready -> StartStatus(StartStatusKind.Fine,
        "The new version is here. Press Install, then Update. If \"Installing…\" stays longer than a minute, " +
            "open GARBY again and press Install once more.")
    update is UpdateState.Downloading -> StartStatus(StartStatusKind.Working,
        "Getting the new version of this app…", update.percent)
    !errorMessage.isNullOrBlank() -> StartStatus(StartStatusKind.Problem, errorMessage)
    isAuthenticating -> StartStatus(StartStatusKind.Working, "Connecting to GARBY…")
    update is UpdateState.Checking -> StartStatus(StartStatusKind.Working, "Looking for a new version of this app…")
    loggedIn -> StartStatus(StartStatusKind.Working, "Opening GARBY…")
    else -> StartStatus(StartStatusKind.Fine, "This app is ready. Press Start Garby.")
}

/** Always there and always the same height, so the button below never moves under a finger. */
@Composable
private fun StartStatusPanel(status: StartStatus) {
    val colour: Color = when (status.kind) {
        StartStatusKind.Working -> GarbyColors.EmberGlow
        StartStatusKind.Fine -> GarbyColors.Ok
        StartStatusKind.Problem, StartStatusKind.Offline -> GarbyColors.Danger
    }
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        glow = colour,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = 60.dp)
        ) {
            IconOrb(
                when (status.kind) {
                    StartStatusKind.Working -> Icons.Rounded.SystemUpdate
                    StartStatusKind.Fine -> Icons.Rounded.CheckCircle
                    StartStatusKind.Problem -> Icons.Rounded.ErrorOutline
                    StartStatusKind.Offline -> Icons.Rounded.WifiOff
                },
                colour,
                size = 36.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(status.text, style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextPrimary)
                if (status.percent != null) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { status.percent / 100f },
                        color = GarbyColors.EmberGlow,
                        trackColor = GarbyColors.TextMuted.copy(alpha = 0.25f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        IconOrb(icon, GarbyColors.EmberGlow, size = 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = GarbyColors.TextPrimary)
            Text(text, style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextSecondary)
        }
    }
}

@Preview(name = "Start", widthDp = 400, heightDp = 860, showBackground = true, backgroundColor = 0xFF0B0305)
@Composable
private fun StartPreview() {
    GarbyTheme {
        StartScreen(loggedIn = false, isAuthenticating = false, errorMessage = null, internetAvailable = true,
            update = UpdateState.Done, onStart = {}, onInstall = {}, onSkipUpdate = {})
    }
}

@Preview(name = "Start, new version", widthDp = 400, heightDp = 860, showBackground = true, backgroundColor = 0xFF0B0305)
@Composable
private fun StartUpdatePreview() {
    GarbyTheme {
        StartScreen(loggedIn = true, isAuthenticating = false, errorMessage = null, internetAvailable = true,
            update = UpdateState.Downloading(40), onStart = {}, onInstall = {}, onSkipUpdate = {})
    }
}
