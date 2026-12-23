package com.pingdns.app

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val BgCanvas = Color(0xFF0B0F17)
private val SurfaceCard = Color(0xFF121826)
private val BorderSubtle = Color(0x14FFFFFF)
private val Emerald = Color(0xFF10B981)
private val EmeraldDark = Color(0xFF052E1E)
private val TextPrimary = Color(0xFFF1F5F9)
private val TextMuted = Color(0xFF94A3B8)
private val Amber = Color(0xFFF59E0B)
private val Danger = Color(0xFFEF4444)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = BgCanvas,
                    surface = SurfaceCard,
                    primary = Emerald,
                    onPrimary = EmeraldDark,
                    onBackground = TextPrimary,
                    onSurface = TextPrimary,
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = BgCanvas) {
                    PingDnsScreen()
                }
            }
        }
    }
}

@Composable
private fun PingDnsScreen() {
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
            .background(BgCanvas)
            .systemBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PingDNS",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "v1.1",
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = TextMuted
            )
        }

        Text(
            text = if (isActive) {
                "Активен: $runningName ($runningIp) · из кэша: $cacheHits"
            } else {
                "Выберите игру и DNS — приложение подберёт самый стабильный"
            },
            fontSize = 12.sp,
            color = if (isActive) Emerald else TextMuted,
            modifier = Modifier.padding(top = 4.dp)
        )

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
                .background(SurfaceCard)
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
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
                        color = TextPrimary
                    )
                    Text(
                        text = "${selectedProvider.primary} / ${selectedProvider.secondary}",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = TextMuted
                    )
                }
                Text(
                    text = if (selectedStats != null) "${selectedStats.medianMs} мс" else "—",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = if (selectedStats != null) Emerald else TextMuted
                )
            }

            if (selectedStats != null) {
                Text(
                    text = "Джиттер ${selectedStats.jitterMs} мс · макс ${selectedStats.maxMs} мс · потери ${selectedStats.lossPercent}%",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = TextMuted,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Anti-spike Gaming Mode toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BgCanvas)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Игровой режим (анти-скачки)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Wi-Fi Low-Latency + кэш DNS + резервный опрос",
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
                Switch(
                    checked = lowLatencyMode,
                    onCheckedChange = { lowLatencyMode = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = EmeraldDark,
                        checkedTrackColor = Emerald,
                        uncheckedThumbColor = TextMuted,
                        uncheckedTrackColor = SurfaceCard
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
                    containerColor = if (isSameActive) Danger else Emerald,
                    contentColor = if (isSameActive) Color.White else EmeraldDark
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
                    color = TextPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "DNS-серверы (сортировка после теста по стабильности)",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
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
                        .background(if (isSelected) Color(0xFF132520) else SurfaceCard)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) Emerald else BorderSubtle,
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
                            color = TextPrimary
                        )
                        Text(
                            text = if (stats != null) {
                                "джиттер ${stats.jitterMs} · макс ${stats.maxMs} мс · потери ${stats.lossPercent}%"
                            } else {
                                "${provider.primary} · ${provider.note}"
                            },
                            fontSize = 11.sp,
                            color = TextMuted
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
                            stats == null -> TextMuted
                            stats.medianMs <= 45 && stats.jitterMs <= 15 -> Emerald
                            stats.medianMs <= 95 -> Amber
                            else -> Danger
                        }
                    )
                }
            }

            item {
                Text(
                    text = "Совет: чтобы убрать скачки до 200 мс в матче, включите Wi-Fi 5 ГГц, закройте фоновые загрузки и отключите экономию батареи для PingDNS и CounterFlame.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun BoxChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = if (selected) EmeraldDark else TextPrimary,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Emerald else SurfaceCard)
            .border(1.dp, if (selected) Emerald else BorderSubtle, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}
