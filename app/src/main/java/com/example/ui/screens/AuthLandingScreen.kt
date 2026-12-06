package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.onGoogleSignInClicked
import com.example.ui.components.NexaErrorCard
import com.example.ui.theme.NexaBackground
import com.example.ui.theme.NexaBorder
import com.example.ui.theme.NexaPrimary
import com.example.ui.theme.NexaPrimaryGlow
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextPrimary
import kotlinx.coroutines.launch

@Composable
fun AuthLandingScreen(
    onAuthSuccess: () -> Unit,
    onContinueAsGuest: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var activeLegalDoc by remember { mutableStateOf<LegalDocType?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    if (activeLegalDoc != null) {
        BackHandler { activeLegalDoc = null }
        LegalPolicyScreen(
            docType = activeLegalDoc!!,
            onBack = { activeLegalDoc = null }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Hero Showcase Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, NexaPrimary.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_nexa_hero_1796545575413),
                    contentDescription = "Nexa Music audio studio soundwave",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    NexaBackground.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(20.dp)
                ) {
                    Text(
                        text = "NEXA MUSIC",
                        style = MaterialTheme.typography.displaySmall,
                        color = NexaTextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Your Music. Your Voice. Your Earnings.",
                        style = MaterialTheme.typography.titleMedium,
                        color = NexaPrimaryGlow
                    )
                }
            }

            // Platform Capabilities
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LandingFeatureTile(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Native Android Audio & MediaSession",
                    subtitle = "Lock-screen & Bluetooth controls, gapless queue management, and validated 30s stream telemetry."
                )
                LandingFeatureTile(
                    icon = Icons.Rounded.VerifiedUser,
                    title = "Binary Magic-Bytes & SHA-256 Upload Guard",
                    subtitle = "Inspect MP3, WAV, and AAC/M4A files on-device with rights ownership protection and zero fake data."
                )
                LandingFeatureTile(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Lyria 3 AI Music Studio & Gemini Transcription",
                    subtitle = "Generate 30s hooks or full studio tracks with Lyria 3 and transcribe vocals or audio into lyrics."
                )
                LandingFeatureTile(
                    icon = Icons.Rounded.Mic,
                    title = "Creator Earnings & Cloud Sync",
                    subtitle = "Real-time Firestore sync across discovery, playlists, analytics, and transparent payout ledgers."
                )
            }

            if (authError != null) {
                NexaErrorCard(message = authError!!)
            }

            // Primary Google Sign-In CTA (Firebase + Jetpack Credential Manager)
            Button(
                onClick = {
                    authError = null
                    isLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            authError = msg
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isLoading = false
                        }
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Connecting with Google…")
                } else {
                    Icon(Icons.Rounded.Login, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Sign in with Google",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Prominent Resilient Guest Mode CTA (Zero friction, Play Store explicit filter ON by default)
            OutlinedButton(
                onClick = onContinueAsGuest,
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("continue_as_guest_button")
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null, tint = NexaPrimaryGlow)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Continue as Guest",
                    style = MaterialTheme.typography.titleSmall,
                    color = NexaTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "Browse channels & stream MP3/MP4 releases right away. Safe-mode hides explicit tracks in Guest Mode.",
                style = MaterialTheme.typography.bodySmall,
                color = NexaTextMuted
            )

            // Legal & Copyright links
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(
                    onClick = { activeLegalDoc = LegalDocType.TERMS },
                    modifier = Modifier.testTag("landing_terms_btn")
                ) {
                    Text("Terms", color = NexaTextMuted)
                }
                TextButton(
                    onClick = { activeLegalDoc = LegalDocType.PRIVACY },
                    modifier = Modifier.testTag("landing_privacy_btn")
                ) {
                    Text("Privacy", color = NexaTextMuted)
                }
                TextButton(
                    onClick = { activeLegalDoc = LegalDocType.DMCA },
                    modifier = Modifier.testTag("landing_dmca_btn")
                ) {
                    Text("DMCA Policy", color = NexaTextMuted)
                }
            }
        }
    }
}

@Composable
private fun LandingFeatureTile(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NexaBorder, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = NexaSurface
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NexaPrimary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = NexaPrimaryGlow)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = NexaTextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = NexaTextMuted
                )
            }
        }
    }
}
