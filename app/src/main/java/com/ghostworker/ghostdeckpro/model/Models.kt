package com.ghostworker.ghostdeckpro.model

enum class PlatformCategory {
    AI, SOCIAL, ACCOUNT
}

data class VpnPresetCountry(
    val code: String,
    val flag: String,
    val country: String,
    val timezone: String,
    val language: String,
    val defaultDns: String = "1.1.1.1"
)

data class VpnProfile(
    val id: String,
    val name: String,
    val country: String = "Japan",
    val timezone: String = "Asia/Tokyo",
    val language: String = "ja-JP",
    val protocol: String = "WireGuard",
    val configText: String = "",
    val proxyHost: String = "",
    val proxyPort: Int = 1080,
    val isActive: Boolean = false,
    val mode: String = "AUTO", // "AUTO" atau "MANUAL"
    val customDns: String = "",
    val autoMatchLocale: Boolean = true,
    val blockWebRtc: Boolean = true,
    val autoClearOnSwitch: Boolean = false
)

object VpnPresets {
    val countries = listOf(
        VpnPresetCountry("US", "🇺🇸", "United States", "America/Los_Angeles", "en-US"),
        VpnPresetCountry("CA", "🇨🇦", "Canada", "America/Toronto", "en-CA"),
        VpnPresetCountry("MX", "🇲🇽", "Mexico", "America/Mexico_City", "es-MX"),
        VpnPresetCountry("AU", "🇦🇺", "Australia", "Australia/Sydney", "en-AU"),
        VpnPresetCountry("JP", "🇯🇵", "Japan", "Asia/Tokyo", "ja-JP"),
        VpnPresetCountry("SG", "🇸🇬", "Singapore", "Asia/Singapore", "en-SG"),
        VpnPresetCountry("SA", "🇸🇦", "Saudi Arabia", "Asia/Riyadh", "ar-SA"),
        VpnPresetCountry("AE", "🇦🇪", "United Arab Emirates", "Asia/Dubai", "ar-AE"),
        VpnPresetCountry("QA", "🇶🇦", "Qatar", "Asia/Qatar", "ar-QA"),
        VpnPresetCountry("KW", "🇰🇼", "Kuwait", "Asia/Kuwait", "ar-KW"),
        VpnPresetCountry("BH", "🇧🇭", "Bahrain", "Asia/Bahrain", "ar-BH"),
        VpnPresetCountry("OM", "🇴🇲", "Oman", "Asia/Muscat", "ar-OM")
    )
}

data class AccountSlot(
    val id: String,
    val platformId: String,
    val number: Int,
    val label: String,
    val userAgent: String,
    val avatarUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val statusTag: String = "AKTIF"
)

data class PlatformItem(
    val id: String,
    val name: String,
    val url: String,
    val category: PlatformCategory,
    val maxSlots: Int = 100,
    val badgeColorHex: Long = 0xFFC9A24B
)

data class AppStateData(
    val slots: List<AccountSlot> = emptyList(),
    val vpn1: VpnProfile = VpnProfile(id = "vpn_1", name = "VPN 1", country = "Japan", timezone = "Asia/Tokyo", language = "ja-JP"),
    val vpn2: VpnProfile = VpnProfile(id = "vpn_2", name = "VPN 2", country = "United States", timezone = "America/Los_Angeles", language = "en-US"),
    val activeVpnId: String? = null
)

object DefaultPlatforms {
    val list = listOf(
        PlatformItem("flow", "Flow", "https://labs.google/fx/tools/flow", PlatformCategory.AI, 100, 0xFF3B82F6),
        PlatformItem("suno", "Suno", "https://suno.com", PlatformCategory.AI, 100, 0xFFF97316),
        PlatformItem("elevenlabs", "ElevenLabs", "https://elevenlabs.io", PlatformCategory.AI, 100, 0xFFE5E7EB),
        PlatformItem("claude", "Claude", "https://claude.ai", PlatformCategory.AI, 100, 0xFFD97757),
        PlatformItem("chatgpt", "ChatGPT", "https://chatgpt.com", PlatformCategory.AI, 100, 0xFF10A37F),
        PlatformItem("gemini", "Gemini", "https://gemini.google.com", PlatformCategory.AI, 100, 0xFF60A5FA),
        PlatformItem("dola", "Dola", "https://www.dola.com", PlatformCategory.AI, 100, 0xFFA855F7),
        PlatformItem("muse_ai", "Muse AI", "https://muse.ai/", PlatformCategory.AI, 100, 0xFF8E161E),
        PlatformItem("cue_manus", "Cue by Manus", "https://manus.im", PlatformCategory.AI, 100, 0xFF38BDF8)
    )
}

object UserAgentPool {
    private val agents = listOf(
        "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.6613.88 Mobile Safari/537.36",
        "Mozilla/5.0 (Linux; Android 14; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/127.0.6533.103 Mobile Safari/537.36",
        "Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.6478.122 Mobile Safari/537.36",
        "Mozilla/5.0 (Linux; Android 14; 2311DRK48G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.6613.127 Mobile Safari/537.36",
        "Mozilla/5.0 (Linux; Android 13; CPH2449) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.6422.165 Mobile Safari/537.36"
    )
    fun random(): String = agents.random()
}
