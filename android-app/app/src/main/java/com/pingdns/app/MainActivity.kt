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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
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
    val alpha: Float,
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
                            SnowOverlay(
                                color = palette.snowColor,
                                baseAlpha = if (palette.isDark) 0.52f else 0.42f
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnowOverlay(
    color: Color,
    baseAlpha: Float
) {
    val flakes = remember {
        val rng = Random(2026)
        List(26) {
            Snowflake(
                xFraction = rng.nextFloat(),
                startY = rng.nextFloat(),
                speed = 0.035f + rng.nextFloat() * 0.045f,
                radiusDp = 1.4f + rng.nextFloat() * 2.0f,
                swayAmp = 8f + rng.nextFloat() * 14f,
                swaySpeed = 0.6f + rng.nextFloat() * 0.9f,
                alpha = 0.35f + rng.nextFloat() * 0.65f,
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
        for (flake in flakes) {
            val yFrac = (flake.startY + elapsedSec * flake.speed) % 1.08f
            val y = (yFrac - 0.04f) * h
            val sway = sin(elapsedSec * flake.swaySpeed + flake.xFraction * 12f) * flake.swayAmp * density
            val x = (flake.xFraction * w + sway).coerceIn(0f, w)
            drawCircle(
                color = color.copy(alpha = (flake.alpha * baseAlpha).coerceIn(0f, 1f)),
                radius = flake.radiusDp * density,
                center = Offset(x, y)
            )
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
                                "Новогодний выпуск · v1.3"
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
                        text = "Wi-Fi Low-Latency + кэш DNS + резервный опрос",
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
            Button(
                onClick = { requestStartOrStop() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSameActive) palette.danger else palette.accent,
                    contentColor = if (isSameActive) Color.White else palette.onAccent
                )
            ) {
                Text(
                    text = when {
                        isSameActive -> "Остановить DNS"
                        isActive -> "Применить ${selectedProvider.name}"
                        else -> "Запустить DNS и играть"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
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
            text = "DNS-серверы · v1.3",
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
                    modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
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
