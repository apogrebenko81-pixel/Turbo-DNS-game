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
    val isActive = runningName != null

    var selectedProvider by remember { mutableStateOf(DnsCatalog.PROVIDERS.first()) }
    var selectedGameIndex by remember { mutableStateOf(0) }
    var isTesting by remember { mutableStateOf(false) }
    val pingMap = remember { mutableStateMapOf<String, Int?>() }

    val selectedGame = DnsCatalog.GAME_DOMAINS[selectedGameIndex]

    fun launchVpnService() {
        val intent = Intent(context, DnsVpnService::class.java).apply {
            action = DnsVpnService.ACTION_START
            putExtra(DnsVpnService.EXTRA_NAME, selectedProvider.name)
            putExtra(DnsVpnService.EXTRA_PRIMARY, selectedProvider.primary)
            putExtra(DnsVpnService.EXTRA_SECONDARY, selectedProvider.secondary)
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
        if (isActive && runningIp == selectedProvider.primary) {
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

    fun runPingTest() {
        if (isTesting) return
        isTesting = true
        pingMap.clear()
        scope.launch {
            var best: DnsProvider? = null
            var bestMs = Int.MAX_VALUE
            for (provider in DnsCatalog.PROVIDERS) {
                val ms = DnsPingTester.measureMedianMs(provider.primary, selectedGame.second)
                pingMap[provider.id] = ms
                if (ms != null && ms < bestMs) {
                    bestMs = ms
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
        Text(
            text = "PingDNS",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = if (isActive) {
                "Активен: $runningName ($runningIp) · трафик игр идёт напрямую"
            } else {
                "Выберите игру и DNS, затем нажмите «Запустить DNS»"
            },
            fontSize = 13.sp,
            color = if (isActive) Emerald else TextMuted,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Game selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DnsCatalog.GAME_DOMAINS.forEachIndexed { idx, (label, _) ->
                val selected = idx == selectedGameIndex
                BoxChip(
                    label = label,
                    selected = selected,
                    onClick = { selectedGameIndex = idx }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Primary Start / Stop Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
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
                val ms = pingMap[selectedProvider.id]
                Text(
                    text = if (ms != null) "$ms мс" else "—",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = if (ms != null) Emerald else TextMuted
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val isSameActive = isActive && runningIp == selectedProvider.primary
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
                    text = if (isSameActive) {
                        "Остановить DNS"
                    } else if (isActive) {
                        "Переключить на ${selectedProvider.name}"
                    } else {
                        "Запустить DNS и играть"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = { runPingTest() },
                enabled = !isTesting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isTesting) {
                        "Замер пинга для ${selectedGame.first}..."
                    } else {
                        "Проверить пинг всех DNS (${selectedGame.first})"
                    },
                    fontSize = 13.sp,
                    color = TextPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Все DNS-серверы",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(DnsCatalog.PROVIDERS, key = { it.id }) { provider ->
                val isSelected = provider.id == selectedProvider.id
                val ms = pingMap[provider.id]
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
                        .padding(horizontal = 14.dp, vertical = 12.dp),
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
                            text = "${provider.primary} · ${provider.note}",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                    Text(
                        text = when {
                            ms != null -> "$ms мс"
                            pingMap.containsKey(provider.id) -> "нет"
                            else -> "—"
                        },
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            ms == null -> TextMuted
                            ms <= 45 -> Emerald
                            ms <= 95 -> Color(0xFFF59E0B)
                            else -> Danger
                        }
                    )
                }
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
