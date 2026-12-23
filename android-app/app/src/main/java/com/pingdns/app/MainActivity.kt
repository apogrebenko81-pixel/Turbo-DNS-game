package com.pingdns.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val PREFS_NAME = "pingdns_prefs"
private const val KEY_DARK_THEME = "dark_theme"
private const val KEY_SNOW_ENABLED = "snow_enabled"

private data class AppPalette(
    val bg: Color,
    val surface: Color,
    val selectedCard: Color,
    val border: Color,
    val accent: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val amber: Color,
    val danger: Color,
    val snowColor: Color,
    val isDark: Boolean,
)

private val DarkPalette = AppPalette(
    bg = Color(0xFF0B0F17),
    surface = Color(0xFF121826),
    selectedCard = Color(0xFF132520),
    border = Color(0x18FFFFFF),
    accent = Color(0xFF10B981),
    onAccent = Color(0xFF052E1E),
    textPrimary = Color(0xFFF1F5F9),
    textMuted = Color(0xFF94A3B8),
    amber = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
    snowColor = Color(0xFFFFFFFF),
    isDark = true,
)

private val LightPalette = AppPalette(
    bg = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    selectedCard = Color(0xFFECFDF5),
    border = Color(0xFFE2E8F0),
    accent = Color(0xFF059669),
    onAccent = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF0F172A),
    textMuted = Color(0xFF475569),
    amber = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    snowColor = Color(0xFF94A3B8),
    isDark = false,
)

private data class Snowflake(
    val xFraction: Float,
    val startY: Float,
    val speed: Float,
    val radiusDp: Float,
    val swayAmp: Float,
    val swaySpeed: Float,
    val spinSpeed: Float,
    val baseAngle: Float,
    val alpha: Float,
    val crystal: Boolean,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialDark = prefs.getBoolean(KEY_DARK_THEME, true)
        val initialSnow = prefs.getBoolean(KEY_SNOW_ENABLED, true)

        setContent {
            var isDark by remember { mutableStateOf(initialDark) }
            var snowEnabled by remember { mutableStateOf(initialSnow) }
            val palette = if (isDark) DarkPalette else LightPalette

            val scheme = if (isDark) {
                darkColorScheme(
                    background = palette.bg,
                    surface = palette.surface,
                    primary = palette.accent,
                    onPrimary = palette.onAccent,
                    onBackground = palette.textPrimary,
                    onSurface = palette.textPrimary,
                )
            } else {
                lightColorScheme(
                    background = palette.bg,
                    surface = palette.surface,
                    primary = palette.accent,
                    onPrimary = palette.onAccent,
                    onBackground = palette.textPrimary,
                    onSurface = palette.textPrimary,
                )
            }

            MaterialTheme(colorScheme = scheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = palette.bg) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        PingDnsScreen(
                            palette = palette,
                            snowEnabled = snowEnabled,
                            onToggleTheme = {
                                val next = !isDark
                                isDark = next
                                prefs.edit().putBoolean(KEY_DARK_THEME, next).apply()
                            },
                            onToggleSnow = {
                                val next = !snowEnabled
                                snowEnabled = next
                                prefs.edit().putBoolean(KEY_SNOW_ENABLED, next).apply()
                            }
                        )
                        if (snowEnabled) {
                            SnowOverlay(isDark = palette.isDark)
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCrystalFlake(
    cx: Float,
    cy: Float,
    radius: Float,
    angleRad: Float,
    color: Color
) {
    val strokeW = (radius * 0.14f).coerceAtLeast(1.1f)
    val branchPos = radius * 0.56f
    val branchLen = radius * 0.30f

    for (i in 0 until 6) {
        val arm = angleRad + (i * (PI / 3.0)).toFloat()
        val cosA = cos(arm)
        val sinA = sin(arm)
        val tipX = cx + cosA * radius
        val tipY = cy + sinA * radius
        drawLine(
            color = color,
            start = Offset(cx, cy),
            end = Offset(tipX, tipY),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )

        val midX = cx + cosA * branchPos
        val midY = cy + sinA * branchPos
        val leftAngle = arm - 0.65f
        val rightAngle = arm + 0.65f
        drawLine(
            color = color,
            start = Offset(midX, midY),
            end = Offset(midX + cos(leftAngle) * branchLen, midY + sin(leftAngle) * branchLen),
            strokeWidth = strokeW * 0.85f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(midX, midY),
            end = Offset(midX + cos(rightAngle) * branchLen, midY + sin(rightAngle) * branchLen),
            strokeWidth = strokeW * 0.85f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun SnowOverlay(isDark: Boolean) {
    val flakes = remember {
        val rng = Random(2026)
        List(30) { idx ->
            val crystal = idx % 3 != 0
            Snowflake(
                xFraction = rng.nextFloat(),
                startY = rng.nextFloat(),
                speed = if (crystal) 0.032f + rng.nextFloat() * 0.038f else 0.022f + rng.nextFloat() * 0.028f,
                radiusDp = if (crystal) 4.2f + rng.nextFloat() * 4.2f else 1.5f + rng.nextFloat() * 1.8f,
                swayAmp = 10f + rng.nextFloat() * 16f,
                swaySpeed = 0.5f + rng.nextFloat() * 0.8f,
                spinSpeed = (rng.nextFloat() - 0.5f) * 0.8f,
                baseAngle = rng.nextFloat() * 6.28f,
                alpha = if (crystal) 0.45f + rng.nextFloat() * 0.40f else 0.25f + rng.nextFloat() * 0.30f,
                crystal = crystal,
            )
        }
    }

    var startNanos by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos == 0L) startNanos = frameNanos
                elapsedSec = (frameNanos - startNanos) / 1_000_000_000f
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val density = this.density

        // Accumulated bottom snowdrift (soft layered pile)
        val grow = (0.55f + (elapsedSec / 12f) * 0.45f).coerceAtMost(1f)
        val driftH = (26f * density) * grow

        val backPath = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h - driftH * 0.85f)
            cubicTo(w * 0.20f, h - driftH * 1.45f, w * 0.38f, h - driftH * 0.45f, w * 0.56f, h - driftH * 1.0f)
            cubicTo(w * 0.75f, h - driftH * 1.50f, w * 0.89f, h - driftH * 0.55f, w, h - driftH * 0.90f)
            lineTo(w, h)
            close()
        }
        drawPath(
            path = backPath,
            color = if (isDark) Color(0x38CBD5E1) else Color(0x66BACCE4)
        )

        val frontPath = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h - driftH * 0.50f)
            cubicTo(w * 0.16f, h - driftH * 0.95f, w * 0.32f, h - driftH * 0.20f, w * 0.48f, h - driftH * 0.68f)
            cubicTo(w * 0.65f, h - driftH * 1.15f, w * 0.82f, h - driftH * 0.28f, w, h - driftH * 0.62f)
            lineTo(w, h)
            close()
        }
        drawPath(
            path = frontPath,
            color = if (isDark) Color(0xB8F1F5F9) else Color(0xE8FFFFFF)
        )

        // Real falling crystal snowflakes + soft background snow
        val flakeRgb = if (isDark) Color(0xFFF1F5F9) else Color(0xFF7691B2)
        for (flake in flakes) {
            val yFrac = (flake.startY + elapsedSec * flake.speed) % 1.12f
            val y = (yFrac - 0.06f) * h
            val sway = sin(elapsedSec * flake.swaySpeed + flake.xFraction * 12f) * flake.swayAmp * density
            val x = (flake.xFraction * w + sway).coerceIn(-20f, w + 20f)
            val a = (if (isDark) flake.alpha else flake.alpha * 0.72f).coerceIn(0f, 1f)
            val rPx = flake.radiusDp * density

            if (flake.crystal) {
                drawCrystalFlake(
                    cx = x,
                    cy = y,
                    radius = rPx,
                    angleRad = flake.baseAngle + elapsedSec * flake.spinSpeed,
                    color = flakeRgb.copy(alpha = a)
                )
            } else {
                drawCircle(
                    color = flakeRgb.copy(alpha = a),
                    radius = rPx,
                    center = Offset(x, y)
                )
            }
        }
    }
}

@Composable
private fun SantaInButtonOverlay(
    triggerId: Int,
    onActiveChange: (Boolean) -> Unit
) {
    val progress = remember { Animatable(0f) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(triggerId) {
        visible = true
        onActiveChange(true)
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2350, easing = LinearEasing)
        )
        visible = false
        onActiveChange(false)
    }

    if (!visible) return

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progress.value
        val w = size.width
        val h = size.height
        val density = this.density

        val fadeIn = (p / 0.10f).coerceIn(0f, 1f)
        val fadeOut = ((1f - p) / 0.12f).coerceIn(0f, 1f)
        val bgAlpha = minOf(fadeIn, fadeOut)

        // Festive night sky inside the button
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF0B1F2E), Color(0xFF0F3530), Color(0xFF0B1F2E))
            ),
            alpha = bgAlpha
        )

        // Twinkling mini stars
        val twinkleA = (0.35f + 0.65f * kotlin.math.abs(sin(p * PI * 9.0).toFloat())) * bgAlpha
        val twinkleB = (0.35f + 0.65f * kotlin.math.abs(cos(p * PI * 8.0).toFloat())) * bgAlpha
        drawCircle(Color(0xFFFDE68A).copy(alpha = twinkleA), radius = 1.6f * density, center = Offset(w * 0.14f, h * 0.24f))
        drawCircle(Color.White.copy(alpha = twinkleB), radius = 1.3f * density, center = Offset(w * 0.28f, h * 0.72f))
        drawCircle(Color(0xFFA7F3D0).copy(alpha = twinkleA), radius = 1.5f * density, center = Offset(w * 0.48f, h * 0.26f))
        drawCircle(Color(0xFFFEF3C7).copy(alpha = twinkleB), radius = 1.4f * density, center = Offset(w * 0.65f, h * 0.74f))
        drawCircle(Color.White.copy(alpha = twinkleA), radius = 1.5f * density, center = Offset(w * 0.82f, h * 0.22f))
        drawCircle(Color(0xFFFDE68A).copy(alpha = twinkleB), radius = 1.2f * density, center = Offset(w * 0.90f, h * 0.65f))

        // Scale Santa + reindeer to fit cleanly inside the button height
        val s = (h * 0.72f) / 60f
        val spriteWidth = 215f * s
        val x = -spriteWidth + (w + spriteWidth + 12f * s) * p
        val y = (h - 60f * s) / 2f - 10f * s + sin(p * PI * 3.0).toFloat() * (2.2f * density)
        val bob = sin(p * PI * 12.0).toFloat() * (2.8f * s)
        val tilt = cos(p * PI * 3.0).toFloat() * 3.5f

        withTransform({
            translate(left = x, top = y)
            rotate(degrees = tilt, pivot = Offset(108f * s, 40f * s))
        }) {
            // Golden stardust trail
            val sparkAlpha = (0.45f + 0.55f * kotlin.math.abs(sin(p * PI * 14.0).toFloat())).coerceIn(0f, 1f)
            drawCircle(Color(0xFFFDE68A).copy(alpha = sparkAlpha), radius = 2.6f * s, center = Offset(8f * s, 60f * s))
            drawCircle(Color(0xFFFEF3C7).copy(alpha = 0.85f), radius = 2.0f * s, center = Offset(22f * s, 52f * s))
            drawCircle(Color(0xFFFBBF24).copy(alpha = sparkAlpha), radius = 3.1f * s, center = Offset(34f * s, 64f * s))
            drawCircle(Color(0xFF34D399).copy(alpha = 0.9f), radius = 2.2f * s, center = Offset(44f * s, 48f * s))
            drawCircle(Color.White.copy(alpha = 0.8f), radius = 1.7f * s, center = Offset(16f * s, 67f * s))

            // Golden reins
            val reins = Path().apply {
                moveTo(112f * s, 45f * s)
                quadraticBezierTo(136f * s, 54f * s, 162f * s, (38f * s) + bob)
            }
            drawPath(
                path = reins,
                color = Color(0xFFFBBF24),
                style = Stroke(width = 2.2f * s, cap = StrokeCap.Round)
            )

            // Green gift sack
            drawOval(
                color = Color(0xFF10B981),
                topLeft = Offset(55f * s, 24f * s),
                size = Size(26f * s, 24f * s)
            )
            drawRoundRect(
                color = Color(0xFFFBBF24),
                topLeft = Offset(63f * s, 21f * s),
                size = Size(10f * s, 4f * s),
                cornerRadius = CornerRadius(2f * s, 2f * s)
            )

            // Santa torso + arm trim
            drawOval(
                color = Color(0xFFDC2626),
                topLeft = Offset(82f * s, 27f * s),
                size = Size(28f * s, 24f * s)
            )
            drawRoundRect(
                color = Color(0xFFF8FAFC),
                topLeft = Offset(101f * s, 38f * s),
                size = Size(12f * s, 5f * s),
                cornerRadius = CornerRadius(2.5f * s, 2.5f * s)
            )
            // Santa face & beard
            drawCircle(Color(0xFFFDBA74), radius = 6.5f * s, center = Offset(97f * s, 22f * s))
            drawOval(
                color = Color.White,
                topLeft = Offset(92f * s, 23f * s),
                size = Size(13f * s, 9f * s)
            )
            // Santa hat
            val hat = Path().apply {
                moveTo(90f * s, 18f * s)
                lineTo(106f * s, 12f * s)
                lineTo(100f * s, 18f * s)
                close()
            }
            drawPath(hat, Color(0xFFDC2626))
            val hatTail = Path().apply {
                moveTo(92f * s, 17f * s)
                lineTo(80f * s, 21f * s)
                lineTo(90f * s, 20f * s)
                close()
            }
            drawPath(hatTail, Color(0xFFDC2626))
            drawRoundRect(
                color = Color(0xFFF8FAFC),
                topLeft = Offset(89f * s, 15f * s),
                size = Size(16f * s, 4.2f * s),
                cornerRadius = CornerRadius(2f * s, 2f * s)
            )
            drawCircle(Color.White, radius = 3.0f * s, center = Offset(79f * s, 22f * s))

            // Sleigh golden runner
            val runner = Path().apply {
                moveTo(50f * s, 67f * s)
                cubicTo(45f * s, 67f * s, 45f * s, 60f * s, 51f * s, 60f * s)
                moveTo(50f * s, 66f * s)
                lineTo(111f * s, 66f * s)
                cubicTo(119f * s, 66f * s, 124f * s, 60f * s, 123f * s, 54f * s)
            }
            drawPath(
                path = runner,
                color = Color(0xFFFBBF24),
                style = Stroke(width = 3.2f * s, cap = StrokeCap.Round)
            )
            drawLine(Color(0xFFF59E0B), Offset(66f * s, 58f * s), Offset(66f * s, 66f * s), strokeWidth = 2.6f * s)
            drawLine(Color(0xFFF59E0B), Offset(100f * s, 58f * s), Offset(100f * s, 66f * s), strokeWidth = 2.6f * s)

            // Sleigh red body
            val hull = Path().apply {
                moveTo(51f * s, 43f * s)
                lineTo(60f * s, 41f * s)
                cubicTo(65f * s, 48f * s, 75f * s, 49f * s, 84f * s, 45f * s)
                lineTo(112f * s, 42f * s)
                cubicTo(118f * s, 42f * s, 121f * s, 49f * s, 117f * s, 56f * s)
                cubicTo(114f * s, 60f * s, 108f * s, 60f * s, 102f * s, 60f * s)
                lineTo(60f * s, 60f * s)
                cubicTo(53f * s, 60f * s, 49f * s, 52f * s, 51f * s, 43f * s)
                close()
            }
            drawPath(hull, Color(0xFFEF4444))

            // Leaping Reindeer (Rudolph)
            withTransform({ translate(top = bob) }) {
                drawLine(Color(0xFF92400E), Offset(157f * s, 50f * s), Offset(144f * s, 62f * s), strokeWidth = 3.5f * s, cap = StrokeCap.Round)
                drawLine(Color(0xFFB45309), Offset(162f * s, 51f * s), Offset(152f * s, 64f * s), strokeWidth = 3.2f * s, cap = StrokeCap.Round)
                drawLine(Color(0xFFB45309), Offset(182f * s, 48f * s), Offset(194f * s, 57f * s), strokeWidth = 3.5f * s, cap = StrokeCap.Round)
                drawLine(Color(0xFF92400E), Offset(185f * s, 45f * s), Offset(200f * s, 50f * s), strokeWidth = 3.2f * s, cap = StrokeCap.Round)
                drawOval(Color(0xFFF8FAFC), topLeft = Offset(146f * s, 41f * s), size = Size(8f * s, 5f * s))
                drawOval(Color(0xFFB45309), topLeft = Offset(152f * s, 37f * s), size = Size(36f * s, 17f * s))
                drawLine(Color(0xFFDC2626), Offset(180f * s, 38f * s), Offset(188f * s, 43f * s), strokeWidth = 3.6f * s, cap = StrokeCap.Round)
                drawCircle(Color(0xFFFBBF24), radius = 2.4f * s, center = Offset(186f * s, 44f * s))
                val neck = Path().apply {
                    moveTo(180f * s, 42f * s)
                    lineTo(189f * s, 26f * s)
                    lineTo(196f * s, 30f * s)
                    lineTo(187f * s, 45f * s)
                    close()
                }
                drawPath(neck, Color(0xFFB45309))
                drawOval(Color(0xFFD97706), topLeft = Offset(189f * s, 21f * s), size = Size(17f * s, 11f * s))
                drawLine(Color(0xFFFDE68A), Offset(191f * s, 22f * s), Offset(188f * s, 10f * s), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
                drawLine(Color(0xFFFDE68A), Offset(189f * s, 15f * s), Offset(184f * s, 12f * s), strokeWidth = 2.0f * s, cap = StrokeCap.Round)
                drawLine(Color(0xFFFDE68A), Offset(194f * s, 21f * s), Offset(197f * s, 9f * s), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
                drawLine(Color(0xFFFDE68A), Offset(196f * s, 14f * s), Offset(202f * s, 12f * s), strokeWidth = 2.0f * s, cap = StrokeCap.Round)
                drawCircle(Color(0xFF0F172A), radius = 1.4f * s, center = Offset(197f * s, 25f * s))
                drawCircle(Color(0xFFEF4444).copy(alpha = 0.45f), radius = 6.0f * s, center = Offset(206f * s, 27f * s))
                drawCircle(Color(0xFFEF4444), radius = 3.2f * s, center = Offset(206f * s, 27f * s))
            }
        }
    }
}

@Composable
private fun PingDnsScreen(
    palette: AppPalette,
    snowEnabled: Boolean,
    onToggleTheme: () -> Unit,
    onToggleSnow: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val runningName by DnsVpnService.runningName.collectAsState()
    val runningIp by DnsVpnService.runningIp.collectAsState()
    val cacheHits by DnsVpnService.cacheHits.collectAsState()
    val lowLatencyRunning by DnsVpnService.lowLatencyActive.collectAsState()
    val isActive = runningName != null

    var selectedProvider by remember { mutableStateOf(DnsCatalog.PROVIDERS.first()) }
    var selectedGameIndex by remember { mutableStateOf(0) }
    var lowLatencyMode by remember { mutableStateOf(true) }
    var isTesting by remember { mutableStateOf(false) }
    var santaTrigger by remember { mutableIntStateOf(0) }
    var santaFlying by remember { mutableStateOf(false) }
    val statsMap = remember { mutableStateMapOf<String, DnsPingStats?>() }

    val selectedGame = DnsCatalog.GAME_DOMAINS[selectedGameIndex]

    fun launchVpnService() {
        val intent = Intent(context, DnsVpnService::class.java).apply {
            action = DnsVpnService.ACTION_START
            putExtra(DnsVpnService.EXTRA_NAME, selectedProvider.name)
            putExtra(DnsVpnService.EXTRA_PRIMARY, selectedProvider.primary)
            putExtra(DnsVpnService.EXTRA_SECONDARY, selectedProvider.secondary)
            putExtra(DnsVpnService.EXTRA_LOW_LATENCY, lowLatencyMode)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stopVpnService() {
        val intent = Intent(context, DnsVpnService::class.java).apply {
            action = DnsVpnService.ACTION_STOP
        }
        context.startService(intent)
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            launchVpnService()
        }
    }

    fun requestStartOrStop() {
        if (isActive && runningIp == selectedProvider.primary && lowLatencyRunning == lowLatencyMode) {
            stopVpnService()
            return
        }
        santaTrigger += 1
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            launchVpnService()
        }
    }

    fun runStabilityTest() {
        if (isTesting) return
        isTesting = true
        statsMap.clear()
        scope.launch {
            var best: DnsProvider? = null
            var bestScore = Double.MAX_VALUE
            for (provider in DnsCatalog.PROVIDERS) {
                val stats = DnsPingTester.measureStats(
                    dnsIp = provider.primary,
                    domain = selectedGame.second,
                    rounds = 6
                )
                statsMap[provider.id] = stats
                if (stats != null && stats.stabilityScore < bestScore) {
                    bestScore = stats.stabilityScore
                    best = provider
                }
            }
            if (best != null) {
                selectedProvider = best
            }
            isTesting = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .systemBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Festive New Year Banner Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.ny_banner),
                contentDescription = "Новогодний баннер",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x550B0F17), Color(0xCC0B0F17))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderTogglePill(
                        label = if (snowEnabled) "Снег: вкл" else "Снег: выкл",
                        palette = DarkPalette,
                        active = snowEnabled,
                        onClick = onToggleSnow
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    HeaderTogglePill(
                        label = if (palette.isDark) "Светлая" else "Тёмная",
                        palette = DarkPalette,
                        active = false,
                        onClick = onToggleTheme
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ny_icon),
                        contentDescription = "Иконка PingDNS",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "PingDNS",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (isActive) {
                                "Активен: $runningName · кэш: $cacheHits"
                            } else {
                                "Новогодний выпуск · v1.6"
                            },
                            fontSize = 11.sp,
                            color = if (isActive) Color(0xFF34D399) else Color(0xFFE2E8F0)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Game selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DnsCatalog.GAME_DOMAINS.forEachIndexed { idx, (label, _) ->
                BoxChip(
                    label = label,
                    selected = idx == selectedGameIndex,
                    palette = palette,
                    onClick = { selectedGameIndex = idx }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Primary Start / Stop Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            val selectedStats = statsMap[selectedProvider.id]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedProvider.name,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${selectedProvider.primary} / ${selectedProvider.secondary}",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.textMuted
                    )
                }
                Text(
                    text = if (selectedStats != null) "${selectedStats.medianMs} мс" else "—",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = if (selectedStats != null) palette.accent else palette.textMuted
                )
            }

            if (selectedStats != null) {
                Text(
                    text = "Джиттер ${selectedStats.jitterMs} мс · макс ${selectedStats.maxMs} мс · потери ${selectedStats.lossPercent}%",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textMuted,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Anti-spike Gaming Mode toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.bg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Игровой режим (анти-скачки)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Wi-Fi Low-Latency · кэш DNS · резерв",
                        fontSize = 11.sp,
                        color = palette.textMuted
                    )
                }
                Switch(
                    checked = lowLatencyMode,
                    onCheckedChange = { lowLatencyMode = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.textMuted,
                        uncheckedTrackColor = palette.surface
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val isSameActive =
                isActive && runningIp == selectedProvider.primary && lowLatencyRunning == lowLatencyMode
            val buttonLabelAlpha by animateFloatAsState(
                targetValue = if (santaFlying) 0.14f else 1f,
                animationSpec = tween(durationMillis = 220),
                label = "btnLabelAlpha"
            )
            Button(
                onClick = { requestStartOrStop() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        santaFlying -> Color(0xFF0B2530)
                        isSameActive -> palette.danger
                        else -> palette.accent
                    },
                    contentColor = if (isSameActive || santaFlying) Color.White else palette.onAccent
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            isSameActive -> "Остановить DNS"
                            isActive -> "Применить ${selectedProvider.name}"
                            else -> "Запустить DNS и играть"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.alpha(buttonLabelAlpha)
                    )
                    if (santaTrigger > 0) {
                        SantaInButtonOverlay(
                            triggerId = santaTrigger,
                            onActiveChange = { santaFlying = it }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = { runStabilityTest() },
                enabled = !isTesting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isTesting) {
                        "Тест стабильности ${selectedGame.first} (6 замеров)..."
                    } else {
                        "Найти самый стабильный DNS (${selectedGame.first})"
                    },
                    fontSize = 12.sp,
                    color = palette.textPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "DNS-серверы · v1.6",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        val displayList = remember(statsMap.size, isTesting) {
            if (statsMap.isEmpty()) {
                DnsCatalog.PROVIDERS
            } else {
                DnsCatalog.PROVIDERS.sortedBy {
                    statsMap[it.id]?.stabilityScore ?: Double.MAX_VALUE
                }
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(displayList, key = { it.id }) { provider ->
                val isSelected = provider.id == selectedProvider.id
                val stats = statsMap[provider.id]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.selectedCard else palette.surface)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) palette.accent else palette.border,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { selectedProvider = provider }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = provider.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (stats != null) {
                                "джиттер ${stats.jitterMs} · макс ${stats.maxMs} мс · потери ${stats.lossPercent}%"
                            } else {
                                "${provider.primary} · ${provider.note}"
                            },
                            fontSize = 11.sp,
                            color = palette.textMuted
                        )
                    }
                    Text(
                        text = when {
                            stats != null -> "${stats.medianMs} мс"
                            statsMap.containsKey(provider.id) -> "нет"
                            else -> "—"
                        },
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            stats == null -> palette.textMuted
                            stats.medianMs <= 45 && stats.jitterMs <= 15 -> palette.accent
                            stats.medianMs <= 95 -> palette.amber
                            else -> palette.danger
                        }
                    )
                }
            }

            item {
                Text(
                    text = "Совет: чтобы убрать скачки до 200 мс в матче, включите Wi-Fi 5 ГГц, закройте фоновые загрузки и отключите экономию батареи для PingDNS и CounterFlame.",
                    fontSize = 11.sp,
                    color = palette.textMuted,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 6.dp, bottom = 38.dp)
                )
            }
        }
    }
}

@Composable
private fun HeaderTogglePill(
    label: String,
    palette: AppPalette,
    active: Boolean,
    onClick: () -> Unit
) {
    Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = if (active) palette.accent else palette.textPrimary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surface)
            .border(1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun BoxChip(
    label: String,
    selected: Boolean,
    palette: AppPalette,
    onClick: () -> Unit
) {
    Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = if (selected) palette.onAccent else palette.textPrimary,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.accent else palette.surface)
            .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}
