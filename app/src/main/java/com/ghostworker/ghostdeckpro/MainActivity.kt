package com.ghostworker.ghostdeckpro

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
    var expandedPlatformId by remember { mutableStateOf<String?>(null) }

    var activeSlot by remember { mutableStateOf<Pair<PlatformItem, AccountSlot>?>(null) }
    var showVpnDialog by remember { mutableStateOf(false) }

    val activeVpn: VpnProfile? = when (state.activeVpnId) {
        "vpn_1" -> state.vpn1
        "vpn_2" -> state.vpn2
        else -> null
    }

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
                        Text("G", color = GdGold, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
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
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Tab Media Sosial siap ditambahkan platform favorit Anda.",
                            color = GdMuted,
                            fontSize = 13.sp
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
    onDeleteSlot: () -> Unit
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(GdBlack)) {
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
            IconButton(onClick = { webViewRef?.reload() }) {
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
                            webViewRef?.reload()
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
    var selectedTab by remember { mutableIntStateOf(0) }
    val current = if (selectedTab == 0) state.vpn1 else state.vpn2
    var country by remember(selectedTab) { mutableStateOf(current.country) }
    var timezone by remember(selectedTab) { mutableStateOf(current.timezone) }
    var language by remember(selectedTab) { mutableStateOf(current.language) }
    var configText by remember(selectedTab) { mutableStateOf(current.configText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GdSurface,
        title = { Text("Koneksi VPN & Proxy", color = GdGold, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Koneksi berlaku untuk semua slot WebView di GhostDeck Pro.",
                    color = GdMuted,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedTab == 0, onClick = { selectedTab = 0 }, label = { Text("VPN 1") })
                    FilterChip(selected = selectedTab == 1, onClick = { selectedTab = 1 }, label = { Text("VPN 2") })
                }
                OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Negara") })
                OutlinedTextField(value = timezone, onValueChange = { timezone = it }, label = { Text("Timezone (contoh: Asia/Tokyo)") })
                OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Bahasa (contoh: ja-JP)") })
                OutlinedTextField(
                    value = configText,
                    onValueChange = { configText = it },
                    label = { Text("Konfigurasi WireGuard (.conf) / Proxy") },
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = GdCrimson),
                onClick = {
                    onSaveProfile(
                        current.copy(country = country, timezone = timezone, language = language, configText = configText),
                        true
                    )
                }
            ) { Text("Simpan & Aktifkan", color = GdGold) }
        },
        dismissButton = {
            TextButton(onClick = {
                onToggleQuick()
                onDismiss()
            }) { Text(if (state.activeVpnId != null) "Matikan VPN" else "Tutup", color = GdMuted) }
        }
    )
}
