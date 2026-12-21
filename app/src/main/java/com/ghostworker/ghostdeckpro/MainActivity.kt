package com.ghostworker.ghostdeckpro

import com.ghostworker.ghostdeckpro.web.AutoProxyFetcher
import com.ghostworker.ghostdeckpro.web.AutoProxyStore
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult

import android.os.Bundle
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ghostworker.ghostdeckpro.data.SlotRepository
import com.ghostworker.ghostdeckpro.model.*
import com.ghostworker.ghostdeckpro.ui.*
import com.ghostworker.ghostdeckpro.web.WebViewCleaner
import com.ghostworker.ghostdeckpro.web.createConfiguredWebView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = SlotRepository(this)
        setContent {
            GhostDeckProTheme {
                GhostDeckProApp(repo)
            }
        }
    }
}

@Composable
fun GhostDeckProApp(repo: SlotRepository) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(repo.load()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var homeFilter by remember { mutableStateOf("SEMUA") }
    var expandedPlatformId by remember { mutableStateOf<String?>(null) }

    var activeSlot by remember { mutableStateOf<Pair<PlatformItem, AccountSlot>?>(null) }
    var showVpnDialog by remember { mutableStateOf(false) }

    val activeVpn: VpnProfile? = when (state.activeVpnId) {
        "vpn_1" -> state.vpn1
        "vpn_2" -> state.vpn2
        else -> null
    }
    LaunchedEffect(activeSlot) {
        if (activeSlot != null) {
            try {
                val cm = android.webkit.CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
                android.webkit.WebStorage.getInstance().deleteAllData()
            } catch (_: Exception) {}
        }
    }
    LaunchedEffect(activeVpn?.id) {
        AutoProxyStore.load(context, activeVpn?.id ?: "default")
        val savedProxy = AutoProxyStore.proxies.getOrNull(AutoProxyStore.index)
        if (!savedProxy.isNullOrBlank() && androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.PROXY_OVERRIDE)) {
            val pc = androidx.webkit.ProxyController.getInstance()
            val cfg = androidx.webkit.ProxyConfig.Builder().addProxyRule(savedProxy).build()
            pc.setProxyOverride(cfg, java.util.concurrent.Executor { it.run() }) { }
        }
    }
    val vpnBadgeText = activeVpn?.let { buildVpnBadgeSummary(it) } ?: "VPN OFF"

    if (activeSlot != null) {
        val (platform, slot) = activeSlot!!
        SlotBrowserScreen(
            platform = platform,
            slot = slot,
            activeVpn = activeVpn,
            onBack = { activeSlot = null },
            onRandomizeUa = {
                state = repo.randomizeUserAgent(state, slot.id)
                val refreshed = state.slots.firstOrNull { it.id == slot.id }
                if (refreshed != null) activeSlot = platform to refreshed
                Toast.makeText(context, "User-Agent diacak ulang", Toast.LENGTH_SHORT).show()
            },
            onDeleteSlot = {
                state = repo.deleteSlot(state, slot.id)
                activeSlot = null
                Toast.makeText(context, "Slot ${slot.label} dihapus", Toast.LENGTH_SHORT).show()
            },
            onUpdateActiveProxy = { newProxy ->
                val target = activeVpn ?: return@SlotBrowserScreen
                val updated = target.copy(configText = newProxy)
                state = repo.updateVpn(state, updated, setActive = true)
            }
        )
        return
    }

    Scaffold(containerColor = GdBlack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF1F090B), GdBlack, GdBlack))
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(GdCrimsonBright, GdBlack)))
                            .border(1.5.dp, GdGold, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "GhostDeck Pro Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("GHOSTDECK PRO", color = GdText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Lisensi: Lifetime • Multi-AI Hub", color = GdGold, fontSize = 11.sp)
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (activeVpn != null) GdCrimson else GdCard)
                        .border(1.5.dp, if (activeVpn != null) GdGold else GdMuted.copy(0.4f), CircleShape)
                        .clickable { showVpnDialog = true },
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("VPN", color = GdText, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(
                        if (activeVpn != null) "ON" else "OFF",
                        color = if (activeVpn != null) GdGold else GdMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari platform atau akun...", color = GdMuted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GdGold) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GdGold,
                        unfocusedBorderColor = GdCrimson.copy(0.6f),
                        focusedTextColor = GdText,
                        unfocusedTextColor = GdText,
                        focusedContainerColor = GdSurface,
                        unfocusedContainerColor = GdSurface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        state = repo.load()
                        Toast.makeText(context, "Daftar diperbarui", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GdCard)
                        .border(1.dp, GdGoldSoft, CircleShape)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = GdGold)
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GdSurface)
                    .padding(4.dp)
            ) {
                listOf("AI", "Media Sosial", "Akun").forEachIndexed { idx, title ->
                    val selected = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) GdCrimson else Color.Transparent)
                            .clickable { selectedTab = idx }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            title,
                            color = if (selected) GdGold else GdMuted,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            when (selectedTab) {
                0 -> {
                    val filtered = DefaultPlatforms.list.filter {
                        val slotCount = state.slots.count { s -> s.platformId == it.id }
                        val matchFilter = when (homeFilter) {
                            "TERISI" -> slotCount > 0
                            "KOSONG" -> slotCount == 0
                            else -> true
                        }
                        matchFilter &&
                        it.category == PlatformCategory.AI &&
                            (searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true))
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { platform ->
                            val platformSlots = state.slots.filter { it.platformId == platform.id }
                            val isExpanded = expandedPlatformId == platform.id

                            PlatformAccordionCard(
                                platform = platform,
                                slots = platformSlots,
                                isExpanded = isExpanded,
                                onToggleExpand = {
                                    expandedPlatformId = if (isExpanded) null else platform.id
                                },
                                onAddSlot = {
                                    state = repo.addSlot(state, platform.id, platform.name, platform.maxSlots)
                                    expandedPlatformId = platform.id
                                },
                                onOpenSlot = { slot -> activeSlot = platform to slot },
                                onDeleteSlot = { slot ->
                                    state = repo.deleteSlot(state, slot.id)
                                    Toast.makeText(context, "${slot.label} dihapus", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
                1 -> {
                    val clipboard = LocalContext.current.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Media Sosial & Backup Data", color = GdGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF1F0D10))
                                .border(1.dp, Color(0xFF4A1D24), RoundedCornerShape(12.dp))
                                .padding(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Total Slot Tersimpan: ${state.slots.size} • VPN Aktif: ${if (state.activeVpnId != null) state.activeVpnId else "OFF"} (2 Profil)",
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Gunakan backup JSON untuk mengamankan seluruh slot Muse AI, Flow, Suno, dan konfigurasi VPN Anda.",
                                    color = GdMuted,
                                    fontSize = 11.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFB91C1C))
                                            .clickable {
                                                val json = repo.exportJson(state)
                                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("GhostDeckBackup", json))
                                                Toast.makeText(context, "Backup JSON disalin ke clipboard!", Toast.LENGTH_SHORT).show()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text("Salin Backup JSON", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Text(
                            "Daftar platform Media Sosial siap diperluas pada pembaruan berikutnya.",
                            color = GdMuted,
                            fontSize = 12.sp
                        )
                    }
                }
                2 -> {
                    AccountSettingsTab(
                        repo = repo,
                        state = state,
                        activeVpn = activeVpn,
                        onOpenVpn = { showVpnDialog = true },
                        onClearAllCache = {
                            val freed = repo.clearAllCaches() / (1024 * 1024)
                            Toast.makeText(context, "Cache dibersihkan (~${freed} MB)", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showVpnDialog) {
        VpnSettingsDialog(
            state = state,
            onDismiss = { showVpnDialog = false },
            onToggleQuick = { state = repo.toggleVpn(state) },
            onSaveProfile = { profile, setActive ->
                state = repo.updateVpn(state, profile, setActive)
                showVpnDialog = false
            }
        )
    }
}

@Composable
fun PlatformAccordionCard(
    platform: PlatformItem,
    slots: List<AccountSlot>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onAddSlot: () -> Unit,
    onOpenSlot: (AccountSlot) -> Unit,
    onDeleteSlot: (AccountSlot) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GdCard)
            .border(1.dp, if (isExpanded) GdGold.copy(0.6f) else GdCrimson.copy(0.45f), RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExpand() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(platform.badgeColorHex).copy(alpha = 0.22f))
                    .border(1.dp, Color(platform.badgeColorHex), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    platform.name.take(1),
                    color = Color(platform.badgeColorHex),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(platform.name, color = GdText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.width(8.dp))
            Text("${slots.size}/${platform.maxSlots}", color = GdGold, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))

            IconButton(
                onClick = onAddSlot,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(GdCrimson)
                    .border(1.dp, GdGoldSoft, CircleShape)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Slot", tint = GdGold, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = "Expand",
                tint = GdMuted
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GdSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (slots.isEmpty()) {
                    Text(
                        "Belum ada slot. Tekan + untuk membuat akun baru.",
                        color = GdMuted,
                        fontSize = 12.sp
                    )
                } else {
                    slots.forEach { slot ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GdCard)
                                .clickable { onOpenSlot(slot) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = GdGold, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(slot.label, color = GdText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text("Sandbox terisolasi", color = GdMuted, fontSize = 10.sp)
                            }
                            IconButton(onClick = { onDeleteSlot(slot) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus", tint = GdCrimsonBright, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SlotBrowserScreen(
    platform: PlatformItem,
    slot: AccountSlot,
    activeVpn: VpnProfile?,
    onBack: () -> Unit,
    onRandomizeUa: () -> Unit,
    onDeleteSlot: () -> Unit,
    onUpdateActiveProxy: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(GdBlack)) {
        // Inovasi 1 & 2: IP/Leak Guard Banner + 1-Tap Fresh Identity
        val isRawWg = activeVpn?.configText?.contains("[Interface]", ignoreCase = true) == true
        val modeLabel = when {
            activeVpn == null -> "DIRECT"
            isRawWg -> "WG .CONF"
            activeVpn.configText.isNotBlank() -> "PROXY"
            else -> "PROXY"
        }
        val webrtcLabel = if (activeVpn?.blockWebRtc == true) "WebRTC OFF" else "WebRTC ON"
        val countryLabel = activeVpn?.country?.ifBlank { "Auto" } ?: "Lokal"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isRawWg || activeVpn == null) Color(0xFF2B0E12) else Color(0xFF0D2118))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "$modeLabel • $countryLabel • $webrtcLabel",
                    color = if (isRawWg) Color(0xFFFBBF24) else Color(0xFFE2E8F0),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                if (isRawWg) {
                    Text(
                        "Perlu WireGuard Android aktif / proxy SOCKS5 lokal",
                        color = Color(0xFFFCA5A5),
                        fontSize = 9.sp
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1E293B))
                        .border(1.dp, Color(0xFF475569), RoundedCornerShape(8.dp))
                        .clickable { webViewRef?.loadUrl("https://api.ipify.org") }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Cek IP", color = Color(0xFFF8FAFC), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF7F1D1D))
                        .border(1.dp, Color(0xFFF59E0B), RoundedCornerShape(8.dp))
                        .clickable {
                            android.webkit.CookieManager.getInstance().removeAllCookies(null)
                            android.webkit.CookieManager.getInstance().flush()
                            webViewRef?.clearCache(true)
                            onRandomizeUa()
                            webViewRef?.let { wv -> if (wv.url.isNullOrBlank() || wv.url == "about:blank") wv.loadUrl(platform.url) else wv.reload() }
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Segarkan ID", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                if (AutoProxyStore.proxies.size > 1) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1D4ED8))
                            .clickable {
                                val nextProxy = AutoProxyStore.next()
                                if (nextProxy != null && androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.PROXY_OVERRIDE)) {
                                    val pc = androidx.webkit.ProxyController.getInstance()
                                    val cfg = androidx.webkit.ProxyConfig.Builder()
                                        .addProxyRule(nextProxy)
                                                                                .build()
                                    pc.setProxyOverride(cfg, java.util.concurrent.Executor { it.run() }) {
                                        onUpdateActiveProxy(nextProxy)
                                        webViewRef?.clearCache(true)
                                        webViewRef?.let { wv -> if (wv.url.isNullOrBlank() || wv.url == "about:blank") wv.loadUrl(platform.url) else wv.reload() }
                                    }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Ganti IP ${if (AutoProxyStore.isCountryMatch) AutoProxyFetcher.toCountryCode(AutoProxyStore.country) else "GLB"} (${AutoProxyStore.index + 1}/${AutoProxyStore.proxies.size})", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF475569))
                                .clickable {
                                    if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.PROXY_OVERRIDE)) {
                                        androidx.webkit.ProxyController.getInstance().clearProxyOverride(java.util.concurrent.Executor { it.run() }) {
                                            onUpdateActiveProxy("")
                                            android.widget.Toast.makeText(context, "Proxy dilepas (Direct)", android.widget.Toast.LENGTH_SHORT).show()
                                            webViewRef?.let { wv -> if (wv.url.isNullOrBlank() || wv.url == "about:blank") wv.loadUrl(platform.url) else wv.reload() }
                                        }
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Direct", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GdSurface)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = GdGold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(slot.label, color = GdText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    if (activeVpn != null) "${activeVpn.country} • ${activeVpn.timezone}" else "Tanpa VPN (Langsung)",
                    color = if (activeVpn != null) GdGold else GdMuted,
                    fontSize = 10.sp
                )
            }
            IconButton(onClick = { webViewRef?.let { wv -> if (wv.url.isNullOrBlank() || wv.url == "about:blank") wv.loadUrl(platform.url) else wv.reload() } }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = GdGold)
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = GdText)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Hapus Cache Saja") },
                        onClick = {
                            WebViewCleaner.clearCacheOnly(webViewRef)
                            showMenu = false
                            Toast.makeText(context, "Cache slot dibersihkan", Toast.LENGTH_SHORT).show()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reset Total (Cookie, Storage, History)") },
                        onClick = {
                            WebViewCleaner.clearTotal(webViewRef)
                            webViewRef?.loadUrl(platform.url)
                            showMenu = false
                            Toast.makeText(context, "Slot direset bersih", Toast.LENGTH_SHORT).show()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Acak Ulang User-Agent") },
                        onClick = {
                            showMenu = false
                            onRandomizeUa()
                            val nextProxy = AutoProxyStore.proxies.getOrNull(AutoProxyStore.index) ?: return@DropdownMenuItem
                            val tag = if (AutoProxyStore.isCountryMatch) AutoProxyStore.country else "GLOBAL"
                                            android.widget.Toast.makeText(context, "IP ${AutoProxyStore.index + 1}/${AutoProxyStore.proxies.size} ($tag): $nextProxy", android.widget.Toast.LENGTH_SHORT).show()
                                            AutoProxyStore.save(context, activeVpn?.id ?: "default")
                                            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.PROXY_OVERRIDE)) {
                                                val pc = androidx.webkit.ProxyController.getInstance()
                                                val cfg = androidx.webkit.ProxyConfig.Builder()
                                                    .addProxyRule(nextProxy)
                                                    .build()
                                                pc.setProxyOverride(cfg, java.util.concurrent.Executor { it.run() }) {
                                                    onUpdateActiveProxy(nextProxy)
                                                    webViewRef?.clearCache(true)
                                                    webViewRef?.let { wv -> if (wv.url.isNullOrBlank() || wv.url == "about:blank") wv.loadUrl(platform.url) else wv.reload() }
                                                }
                                            } else {
                                                onUpdateActiveProxy(nextProxy)
                                                webViewRef?.clearCache(true)
                                                webViewRef?.let { wv -> if (wv.url.isNullOrBlank() || wv.url == "about:blank") wv.loadUrl(platform.url) else wv.reload() }
                                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus Slot Ini", color = GdCrimsonBright) },
                        onClick = {
                            showMenu = false
                            onDeleteSlot()
                        }
                    )
                }
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                createConfiguredWebView(ctx, slot, platform.url, activeVpn) {}
                    .also { webViewRef = it }
            }
        )
    }
}

@Composable
fun AccountSettingsTab(
    repo: SlotRepository,
    state: AppStateData,
    activeVpn: VpnProfile?,
    onOpenVpn: () -> Unit,
    onClearAllCache: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = GdCard), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Status Aplikasi", color = GdGold, fontWeight = FontWeight.Bold)
                Text("Total Slot Aktif: ${state.slots.size}", color = GdText, fontSize = 13.sp)
                Text("Ukuran Cache & Sandbox: ${repo.getTotalAppDataMb()}", color = GdMuted, fontSize = 12.sp)
                Text(
                    "VPN Aktif: ${activeVpn?.let { "${it.name} (${it.country})" } ?: "OFF"}",
                    color = GdText,
                    fontSize = 13.sp
                )
            }
        }

        Button(
            onClick = onOpenVpn,
            colors = ButtonDefaults.buttonColors(containerColor = GdCrimson),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Atur VPN 1 / VPN 2 & Negara", color = GdGold)
        }

        OutlinedButton(
            onClick = onClearAllCache,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Bersihkan Semua Cache Global", color = GdText)
        }
    }
}

@Composable
fun VpnSettingsDialog(
    state: AppStateData,
    onDismiss: () -> Unit,
    onToggleQuick: () -> Unit,
    onSaveProfile: (VpnProfile, Boolean) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedTab by remember { mutableIntStateOf(if (state.activeVpnId == "vpn_2") 1 else 0) }
    val current = if (selectedTab == 0) state.vpn1 else state.vpn2
    var country by remember(selectedTab) { mutableStateOf(current.country) }
    var timezone by remember(selectedTab) { mutableStateOf(current.timezone) }
    var language by remember(selectedTab) { mutableStateOf(current.language) }
    var configText by remember(selectedTab) { mutableStateOf(current.configText) }
    val autoScope = rememberCoroutineScope()
    var autoProxyList by remember(selectedTab) { mutableStateOf(AutoProxyStore.proxies) }
    var autoProxyIndex by remember(selectedTab) { mutableStateOf(AutoProxyStore.index) }
    LaunchedEffect(current.id) {
        AutoProxyStore.load(context, current.id)
        autoProxyList = AutoProxyStore.proxies
        autoProxyIndex = if (AutoProxyStore.proxies.isEmpty()) 0 else AutoProxyStore.index.coerceIn(0, AutoProxyStore.proxies.lastIndex)
    }
    var autoProxyStatus by remember(selectedTab) { mutableStateOf("") }
    var autoFetching by remember(selectedTab) { mutableStateOf(false) }
    var showConfigInput by remember { mutableStateOf(false) }
    var vpnMode by remember(selectedTab) { mutableStateOf(current.mode) }
    var customDns by remember(selectedTab) { mutableStateOf(current.customDns) }
    var autoMatchLocale by remember(selectedTab) { mutableStateOf(current.autoMatchLocale) }
    var blockWebRtc by remember(selectedTab) { mutableStateOf(current.blockWebRtc) }
    var autoClearOnSwitch by remember(selectedTab) { mutableStateOf(current.autoClearOnSwitch) }

    val isCurrentActive = state.activeVpnId == current.id

    // Quadruple: Flag, Country Name, Timezone, Language
    val locationList = com.ghostworker.ghostdeckpro.model.VpnPresets.countries.map { listOf(it.flag, it.country, it.timezone, it.language) }

    val confPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    configText = reader.readText()
                    showConfigInput = true
                }
            } catch (_: Exception) {
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF061B24)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Koneksi", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("VPN & PROXY", color = Color(0xFF26A69A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("TUTUP", color = Color(0xFF8FB4BE), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Segmented Pill Toggle VPN 1 | VPN 2
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF0D2B36))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0 to "VPN 1", 1 to "VPN 2").forEach { (idx, label) ->
                        val selected = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) Color(0xFF1F7A8C) else Color.Transparent)
                                .clickable { selectedTab = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else Color(0xFF8FB4BE),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    "PILIH LOKASI",
                    color = Color(0xFF8FB4BE),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                // Scrollable list lokasi dengan bendera + tanda centang
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(locationList) { item ->
                        val flag = item[0]
                        val cName = item[1]
                        val cTz = item[2]
                        val cLang = item[3]
                        val isSelected = country.equals(cName, ignoreCase = true)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) Color(0xFF0E4452) else Color(0xFF0A2430))
                                .border(
                                    width = if (isSelected) 1.dp else 0.dp,
                                    color = if (isSelected) Color(0xFF38BDF8) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    country = cName
                                AutoProxyStore.clear(context, current.id)
                                autoProxyList = emptyList()
                                autoProxyIndex = 0
                                autoProxyStatus = "" 
                                autoProxyList = emptyList()
                                autoProxyIndex = 0
                                autoProxyStatus = "" 
                                    timezone = cTz
                                    language = cLang
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(flag, fontSize = 18.sp)
                            Text(
                                text = if (isSelected) "✓ $cName" else cName,
                                color = if (isSelected) Color(0xFF67E8F9) else Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = cLang,
                                color = Color(0xFF7EA2AD),
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                // Panel Power Button bulat besar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF08222E))
                        .padding(vertical = 12.dp, horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(if (isCurrentActive) Color(0xFF0D9488) else Color(0xFF0B3544))
                            .border(
                                2.dp,
                                if (isCurrentActive) Color(0xFF5EEAD4) else Color(0xFF38BDF8),
                                CircleShape
                            )
                            .clickable {
                                if (isCurrentActive) {
                                    onToggleQuick()
                                } else {
                                    onSaveProfile(
                                        current.copy(
                                            country = country,
                                            timezone = timezone,
                                            language = language,
                                            configText = configText
                                        ),
                                        true
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⏻",
                            color = if (isCurrentActive) Color.White else Color(0xFF67E8F9),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (isCurrentActive) "Terhubung • $country" else "Belum terhubung",
                        color = if (isCurrentActive) Color(0xFF5EEAD4) else Color(0xFFB0CAD1),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Koneksi berlaku untuk semua slot WebView di GhostDeck Pro.",
                        color = Color(0xFF7EA2AD),
                        fontSize = 10.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF0E3D4A))
                                .border(1.dp, Color(0xFF26A69A), RoundedCornerShape(50))
                                .clickable { showConfigInput = !showConfigInput }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (showConfigInput) "TUTUP PROXY / .CONF" else "GHOSTDECK VPN • ATUR PROXY",
                                color = Color(0xFF5EEAD4),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Toggle Mode AUTO | MANUAL
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF061B24))
                        .border(1.dp, Color(0xFF1F7A8C), RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("AUTO" to "AUTO (Preset)", "MANUAL" to "MANUAL (Penuh)").forEach { (key, label) ->
                        val active = vpnMode == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(0xFF1F7A8C) else Color.Transparent)
                                .clickable {
                                    vpnMode = key
                                    AutoProxyStore.lastVpnMode = key
                                    AutoProxyStore.save(context, current.id)
                                    if (key == "MANUAL") showConfigInput = true
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else Color(0xFF8FB4BE),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (vpnMode == "AUTO") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (autoFetching) Color(0xFF1E293B) else Color(0xFF0E3D4A))
                                    .border(1.dp, Color(0xFF1F7A8C), RoundedCornerShape(8.dp))
                                    .clickable(enabled = !autoFetching) {
                                        autoFetching = true
                                        autoProxyStatus = "Mengambil proxy $country..."
                                        autoScope.launch {
                                            val res = AutoProxyFetcher.fetchForCountry(country)
                                            autoFetching = false
                                            if (res.proxies.isNotEmpty()) {
                                                autoProxyList = res.proxies
                                                autoProxyIndex = 0
                                                configText = res.proxies[0]
                                                autoProxyStatus = if (res.isCountryMatch) {
                                                    "OK • ${res.source} • 1/${res.proxies.size}: ${res.proxies[0]}"
                                                } else {
                                                    "FALLBACK GLOBAL • ${res.source} • 1/${res.proxies.size}: ${res.proxies[0]}"
                                                }
                                            } else {
                                                autoProxyList = emptyList()
                                                autoProxyStatus = "Gagal: ${res.error ?: "tidak ada proxy"}"
                                            }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (autoFetching) "Mencari..." else "Ambil Proxy ($country)",
                                    color = Color(0xFFE0F2FE),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (autoProxyList.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF1D4ED8))
                                        .clickable {
                                            val nextProxy = AutoProxyStore.next() ?: return@clickable
                                            val nextIdx = AutoProxyStore.index
                                            autoProxyIndex = nextIdx
                                            configText = nextProxy
                                            autoProxyStatus = "Ganti IP • ${nextIdx + 1}/${autoProxyList.size}: $nextProxy"
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Ganti IP",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (autoProxyStatus.isNotBlank()) {
                            Text(
                                text = autoProxyStatus,
                                color = if (autoProxyStatus.startsWith("Gagal")) Color(0xFFF87171) else Color(0xFF34D399),
                                fontSize = 10.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Sakelar Auto-Match, WebRTC & Auto-Clear
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF08222E))
                        .border(1.dp, Color(0xFF164E63), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Auto-Match Timezone & Bahasa", color = Color(0xFFE0F2FE), fontSize = 11.sp)
                        Switch(checked = autoMatchLocale, onCheckedChange = { autoMatchLocale = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Blokir Kebocoran WebRTC", color = Color(0xFFE0F2FE), fontSize = 11.sp)
                        Switch(checked = blockWebRtc, onCheckedChange = { blockWebRtc = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Auto-Clear Sesi saat Ganti VPN", color = Color(0xFFE0F2FE), fontSize = 11.sp)
                        Switch(checked = autoClearOnSwitch, onCheckedChange = { autoClearOnSwitch = it })
                    }
                    // Tombol Cepat Cek IP & Leak Test
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0E3D4A))
                                .border(1.dp, Color(0xFF26A69A), RoundedCornerShape(8.dp))
                                .clickable {
                                    val intent = android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://whoer.net")
                                    )
                                    context.startActivity(intent)
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "CEK IP & LEAK (WHOER)",
                                color = Color(0xFF5EEAD4),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0E3D4A))
                                .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(8.dp))
                                .clickable {
                                    val intent = android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://browserleaks.com/webrtc")
                                    )
                                    context.startActivity(intent)
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "TES WEBRTC",
                                color = Color(0xFF7DD3FC),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    val confPickerLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocument()
                    ) { uri ->
                        if (uri != null) {
                            try {
                                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                if (!text.isNullOrBlank()) {
                                    configText = text.trim()
                                    vpnMode = "MANUAL"
                                    AutoProxyStore.lastVpnMode = "MANUAL"
                                    AutoProxyStore.clear(context, current.id)
                                    autoProxyList = emptyList()
                                    autoProxyIndex = 0
                                    autoProxyStatus = ""
                                }
                            } catch (_: Exception) {}
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1E293B))
                            .border(1.dp, Color(0xFF64748B), RoundedCornerShape(8.dp))
                            .clickable {
                                confPickerLauncher.launch(arrayOf("*/*"))
                            }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "IMPOR FILE .CONF (WIREGUARD)",
                            color = Color(0xFFE2E8F0),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Indikator Validasi Format configText
                    val trimmedCfg = configText.trim()
                    val isValidManualConfig = trimmedCfg.isEmpty() ||
                        trimmedCfg.contains("[Interface]", ignoreCase = true) ||
                        trimmedCfg.contains("[Peer]", ignoreCase = true) ||
                        trimmedCfg.startsWith("http://", true) ||
                        trimmedCfg.startsWith("https://", true) ||
                        trimmedCfg.startsWith("socks5://", true) ||
                        Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+:\\d+").containsMatchIn(trimmedCfg)
                    val (cfgLabel, cfgColor) = when {
                        trimmedCfg.isEmpty() -> "Status config: Kosong (opsional di Mode AUTO)" to Color(0xFF94A3B8)
                        trimmedCfg.contains("[Interface]", ignoreCase = true) || trimmedCfg.contains("[Peer]", ignoreCase = true) ->
                            "Terdeteksi: WireGuard .conf" to Color(0xFF4ADE80)
                        trimmedCfg.startsWith("http://", true) || trimmedCfg.startsWith("https://", true) ||
                            trimmedCfg.startsWith("socks5://", true) || Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+:\\d+").containsMatchIn(trimmedCfg) ->
                            "Terdeteksi: Proxy HTTP/SOCKS5" to Color(0xFF38BDF8)
                        else -> "Format belum dikenali (cek kembali)" to Color(0xFFFBBF24)
                    }
                    Text(
                        text = cfgLabel,
                        color = cfgColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    if (vpnMode == "MANUAL") {
                        OutlinedTextField(
                            value = customDns,
                            onValueChange = { customDns = it },
                            label = { Text("Custom DNS / DoH (opsional)", fontSize = 11.sp) },
                            placeholder = { Text("1.1.1.1 atau https://dns.google/dns-query", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val trimmedDns = customDns.trim()
                        val (dnsStatus, dnsColor) = when {
                            trimmedDns.isEmpty() -> "DNS: Default sistem" to Color(0xFF94A3B8)
                            trimmedDns.startsWith("https://", ignoreCase = true) -> "Terdeteksi: DoH URL" to Color(0xFF4ADE80)
                            Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(trimmedDns) -> "Terdeteksi: IPv4 DNS" to Color(0xFF38BDF8)
                            else -> "Format DNS belum valid" to Color(0xFFFBBF24)
                        }
                        Text(
                            text = dnsStatus,
                            color = dnsColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (showConfigInput) {
                    OutlinedTextField(
                        value = configText,
                        onValueChange = { configText = it },
                        label = { Text("Proxy (http/socks5://ip:port) atau .conf") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = { confPicker.launch(arrayOf("*/*")) }
                    ) {
                        Text("Import file .conf WireGuard", color = GdGold, fontSize = 12.sp)
                    }
                }
            }
        }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    TextButton(onClick = {
                        onSaveProfile(
                            current.copy(
                        country = country,
                        timezone = timezone,
                        language = language,
                        configText = configText,
                        mode = vpnMode,
                        customDns = customDns,
                        autoMatchLocale = autoMatchLocale,
                        blockWebRtc = blockWebRtc,
                        autoClearOnSwitch = autoClearOnSwitch
                    ),
                    isCurrentActive
                )
                onDismiss()
            }) { Text("SIMPAN", color = Color(0xFF5EEAD4), fontWeight = FontWeight.Bold) }
            }
    }
}

fun buildVpnBadgeSummary(profile: com.ghostworker.ghostdeckpro.model.VpnProfile): String {
    val webrtc = if (profile.blockWebRtc) "WebRTC OFF" else "WebRTC ON"
    val dns = if (profile.customDns.isNotBlank()) "DNS Custom" else "DNS Auto"
    val code = com.ghostworker.ghostdeckpro.model.VpnPresets.countries
        .firstOrNull { it.country.equals(profile.country, ignoreCase = true) }?.code
        ?: profile.country.take(2).uppercase()
    return "${profile.mode} • $code • $webrtc • $dns"
}
