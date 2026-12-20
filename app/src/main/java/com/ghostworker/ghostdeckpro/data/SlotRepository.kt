package com.ghostworker.ghostdeckpro.data

import android.webkit.CookieManager
import android.webkit.WebStorage

import android.content.Context
import com.ghostworker.ghostdeckpro.model.AccountSlot
import com.ghostworker.ghostdeckpro.model.AppStateData
import com.ghostworker.ghostdeckpro.model.UserAgentPool
import com.ghostworker.ghostdeckpro.model.VpnProfile
import com.google.gson.Gson
import java.io.File
import java.util.UUID

class SlotRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("ghostdeck_pro_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val key = "app_state_v1"

    fun load(): AppStateData {
        val raw = prefs.getString(key, null) ?: return AppStateData()
        return runCatching { gson.fromJson(raw, AppStateData::class.java) }.getOrDefault(AppStateData())
    }

    fun save(state: AppStateData) {
        prefs.edit().putString(key, gson.toJson(state)).apply()
    }

    fun addSlot(state: AppStateData, platformId: String, platformName: String, maxSlots: Int = 100): AppStateData {
        val existing = state.slots.filter { it.platformId == platformId }
        if (existing.size >= maxSlots) return state
        val nextNum = (existing.maxOfOrNull { it.number } ?: 0) + 1
        val newSlot = AccountSlot(
            id = "${platformId}_${UUID.randomUUID().toString().take(8)}",
            platformId = platformId,
            number = nextNum,
            label = "$platformName $nextNum",
            userAgent = UserAgentPool.random()
        )
        return state.copy(slots = state.slots + newSlot).also { save(it) }
    }

    fun deleteSlot(state: AppStateData, slotId: String): AppStateData {
        deleteSlotSandboxFiles(slotId)
        return state.copy(slots = state.slots.filterNot { it.id == slotId }).also { save(it) }
    }

    fun randomizeUserAgent(state: AppStateData, slotId: String): AppStateData {
        val updated = state.slots.map {
            if (it.id == slotId) it.copy(userAgent = UserAgentPool.random()) else it
        }
        return state.copy(slots = updated).also { save(it) }
    }

    fun clearWebSession() {
        try {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
            WebStorage.getInstance().deleteAllData()
        } catch (_: Exception) {}
    }

    fun updateVpn(state: AppStateData, profile: VpnProfile, setActive: Boolean): AppStateData {
        val prevActive = state.activeVpnId
        val newState = when (profile.id) {
            "vpn_1" -> state.copy(vpn1 = profile, activeVpnId = if (setActive) "vpn_1" else state.activeVpnId)
            "vpn_2" -> state.copy(vpn2 = profile, activeVpnId = if (setActive) "vpn_2" else state.activeVpnId)
            else -> state
        }
        if (setActive && profile.autoClearOnSwitch && prevActive != profile.id) {
            clearWebSession()
        }
        return newState.also { save(it) }
    }

    fun toggleVpn(state: AppStateData): AppStateData {
        val next = if (state.activeVpnId == null) "vpn_1" else null
        if (next != null && state.vpn1.autoClearOnSwitch) {
            clearWebSession()
        }
        return state.copy(activeVpnId = next).also { save(it) }
    }

    fun deleteSlotSandboxFiles(slotId: String) {
        val base = context.dataDir
        File(base, "app_webview_$slotId").deleteRecursively()
        File(context.cacheDir, "slot_$slotId").deleteRecursively()
    }

    fun clearAllCaches(): Long {
        val before = dirSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        return before
    }

    fun getTotalAppDataMb(): String {
        val total = dirSize(context.cacheDir) + (context.dataDir.listFiles()
            ?.filter { it.name.startsWith("app_webview_") }
            ?.sumOf { dirSize(it) } ?: 0L)
        val mb = total / (1024.0 * 1024.0)
        return String.format("%.1f MB", mb)
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }

    fun exportJson(state: AppStateData): String = gson.toJson(state)

    fun importJson(raw: String): AppStateData? =
        runCatching { gson.fromJson(raw, AppStateData::class.java) }.getOrNull()
}
