package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.ui.components.AuroraAtmosphericBackground
import com.example.ui.components.HudPanel
import com.example.ui.theme.AgentOsTheme
import com.example.ui.theme.SyneFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val p = AgentOsTheme.palette

    var isCheckingSession by remember { mutableStateOf(true) }
    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSession = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingSession = false
            },
            scope = scope
        )
    }

    AuroraAtmosphericBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OrbitalCrestGraphic()

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "AGENTOS",
                    style = TextStyle(
                        fontFamily = SyneFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        letterSpacing = 4.sp,
                        brush = Brush.linearGradient(
                            colors = listOf(p.textPrimary, p.primary, p.auroraAccent, p.tertiary)
                        )
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Aquarius Sentience Kernel · Cloud Sync",
                    style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.6.sp),
                    color = p.primary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Sign in with Google to unlock your isolated Firestore world checkpoints, immutable SHA-256 claims ledger, and Gemini cognition workspace.",
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = p.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                HudPanel(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AuthFeatureRow(
                            icon = Icons.Rounded.CloudDone,
                            accent = p.primary,
                            title = "Isolated Cloud Checkpoints",
                            subtitle = "World snapshots sync under your private user path."
                        )
                        AuthFeatureRow(
                            icon = Icons.Rounded.VerifiedUser,
                            accent = p.secondary,
                            title = "Immutable Claims Ledger",
                            subtitle = "Append-only SHA-256 proof chains sealed in Firestore."
                        )
                        AuthFeatureRow(
                            icon = Icons.Rounded.AutoAwesome,
                            accent = p.auroraAccent,
                            title = "Live Gemini Cognition",
                            subtitle = "Real-time agent thought chains via Firebase AI Logic."
                        )
                        AuthFeatureRow(
                            icon = Icons.Rounded.Lock,
                            accent = p.tertiary,
                            title = "Zero-Trust Security Rules",
                            subtitle = "Cross-user reads and writes are strictly denied."
                        )
                    }
                }

                if (errorMessage != null) {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = p.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, p.error.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Sign-in error",
                                tint = p.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = p.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                Button(
                    onClick = {
                        errorMessage = null
                        isSigningIn = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isSigningIn = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isSigningIn = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isSigningIn = false
                                errorMessage = "Sign-in was cancelled. Select a Google account to continue."
                            }
                        )
                    },
                    enabled = !isSigningIn && !isCheckingSession,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = p.voidDeep,
                        disabledContainerColor = p.surfaceElevated.copy(alpha = 0.5f),
                        disabledContentColor = p.textMuted
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (!isSigningIn && !isCheckingSession) {
                                Brush.horizontalGradient(
                                    colors = listOf(p.primary, p.secondary, p.tertiary)
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(p.surfaceElevated, p.surfaceGlass)
                                )
                            }
                        )
                        .testTag("google_sign_in_button")
                ) {
                    if (isSigningIn || isCheckingSession) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = p.primary,
                            strokeWidth = 2.2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isCheckingSession) "Checking session…" else "Signing in…",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Sign in with Google",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Protected by Firebase Authentication & Firestore Enterprise Rules",
                    style = MaterialTheme.typography.labelSmall,
                    color = p.textMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    val p = AgentOsTheme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.08f))
                    )
                )
                .border(1.dp, accent.copy(alpha = 0.36f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = p.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = p.textMuted
            )
        }
    }
}

@Composable
private fun OrbitalCrestGraphic() {
    val p = AgentOsTheme.palette
    val infinite = rememberInfiniteTransition(label = "auth_orbit")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_phase"
    )

    Canvas(modifier = Modifier.size(134.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = size.minDimension * 0.44f
        val innerR = size.minDimension * 0.29f

        // Layered Aquarius aurora halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.primary.copy(alpha = 0.34f), p.auroraAccent.copy(alpha = 0.16f), Color.Transparent),
                center = center,
                radius = size.minDimension * 0.56f
            ),
            radius = size.minDimension * 0.56f,
            center = center
        )

        // Subtle Aquarius twin current wave
        for (waveIdx in -1..1 step 2) {
            val path = Path()
            val yBase = center.y + waveIdx * 10.dp.toPx()
            val amp = 3.2.dp.toPx()
            for (step in 0..24) {
                val t = step / 24f
                val x = center.x - outerR * 0.9f + t * outerR * 1.8f
                val y = yBase + sin(t * PI * 3.0 + phase * 1.6f + waveIdx).toFloat() * amp
                if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = (if (waveIdx < 0) p.primary else p.tertiary).copy(alpha = 0.24f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(p.primary.copy(alpha = 0.58f), p.auroraAccent.copy(alpha = 0.36f), p.tertiary.copy(alpha = 0.52f), p.primary.copy(alpha = 0.58f))
            ),
            radius = outerR,
            center = center,
            style = Stroke(width = 1.8.dp.toPx())
        )
        drawCircle(
            color = p.auroraAccent.copy(alpha = 0.45f),
            radius = innerR,
            center = center,
            style = Stroke(width = 1.4.dp.toPx())
        )

        // 5 Meridian orbiting nodes
        val nodeColors = listOf(p.primary, p.secondary, p.tertiary, p.auroraAccent, p.primary)
        for (i in 0 until 5) {
            val angle = phase + (i * (2 * PI / 5)).toFloat()
            val pos = Offset(
                x = center.x + cos(angle) * outerR,
                y = center.y + sin(angle) * outerR
            )
            drawLine(
                color = nodeColors[i].copy(alpha = 0.28f),
                start = center,
                end = pos,
                strokeWidth = 1.2.dp.toPx()
            )
            drawCircle(
                color = nodeColors[i].copy(alpha = 0.35f),
                radius = 8.dp.toPx(),
                center = pos
            )
            drawCircle(
                color = nodeColors[i],
                radius = 4.2.dp.toPx(),
                center = pos
            )
        }

        // Core transcendent nucleus
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.textPrimary, p.primary, p.auroraAccent),
                center = center,
                radius = 18.dp.toPx()
            ),
            radius = 15.dp.toPx(),
            center = center
        )
        drawCircle(
            color = p.textPrimary,
            radius = 4.5.dp.toPx(),
            center = center
        )
    }
}
