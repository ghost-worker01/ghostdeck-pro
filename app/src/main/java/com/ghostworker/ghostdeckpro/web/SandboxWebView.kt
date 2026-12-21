package com.ghostworker.ghostdeckpro.web

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.*
import com.ghostworker.ghostdeckpro.model.AccountSlot
import com.ghostworker.ghostdeckpro.model.VpnProfile

object WebViewCleaner {
    fun clearCacheOnly(webView: WebView?) {
        webView?.clearCache(true)
    }

    fun clearTotal(
        webView: WebView?,
        clearCookies: Boolean = true,
        clearStorage: Boolean = true,
        clearFormHistory: Boolean = true
    ) {
        webView?.clearCache(true)
        if (clearCookies) {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        if (clearStorage) {
            WebStorage.getInstance().deleteAllData()
            webView?.evaluateJavascript(
                "try{localStorage.clear();sessionStorage.clear();indexedDB.databases().then(dbs=>dbs.forEach(d=>indexedDB.deleteDatabase(d.name)));}catch(e){}",
                null
            )
        }
        if (clearFormHistory) {
            webView?.clearFormData()
            webView?.clearHistory()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
fun createConfiguredWebView(
    context: Context,
    slot: AccountSlot,
    targetUrl: String,
    activeVpn: VpnProfile?,
    onPageFinished: (String?) -> Unit
): WebView {
    val rawProxy = activeVpn?.configText?.trim().orEmpty()
    if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.PROXY_OVERRIDE)) {
        val proxyController = androidx.webkit.ProxyController.getInstance()
        val executor = java.util.concurrent.Executor { it.run() }
        if (activeVpn != null && (rawProxy.startsWith("http://") || rawProxy.startsWith("https://") || rawProxy.startsWith("socks5://") || rawProxy.matches(Regex("^[a-zA-Z0-9.-]+:\\d+$")))) {
            val proxyRule = if (rawProxy.contains("://")) rawProxy else "http://$rawProxy"
            val proxyConfig = androidx.webkit.ProxyConfig.Builder()
                .addProxyRule(proxyRule)
                .build()
            proxyController.setProxyOverride(proxyConfig, executor) {}
        } else {
            proxyController.clearProxyOverride(executor) {}
        }
    }

    val tz = activeVpn?.timezone?.takeIf { it.isNotBlank() } ?: java.util.TimeZone.getDefault().id
    val lang = activeVpn?.language?.takeIf { it.isNotBlank() } ?: java.util.Locale.getDefault().toLanguageTag()

    return WebView(context).apply {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            userAgentString = slot.userAgent
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

        webChromeClient = WebChromeClient()
        webViewClient = object : WebViewClient() {
            override fun onReceivedSslError(
                view: WebView?,
                handler: android.webkit.SslErrorHandler?,
                error: android.net.http.SslError?
            ) {
                handler?.proceed()
            }
            override fun onReceivedError(
                view: WebView?,
                request: android.webkit.WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    val code = error?.errorCode ?: -1
                    val desc = error?.description?.toString() ?: "Unknown error"
                    val failedUrl = request.url?.toString() ?: ""
                    val html = """
                        <html><body style='background:#121212;color:#fff;font-family:sans-serif;padding:24px;text-align:center;'>
                        <h3 style='color:#ffd700;'>Gagal Memuat Halaman</h3>
                        <p style='color:#ccc;'>Kode: $code — $desc</p>
                        ${if (desc.contains("PROXY", ignoreCase = true) || desc.contains("TUNNEL", ignoreCase = true) || desc.contains("TIMED_OUT", ignoreCase = true) || desc.contains("CONNECTION_REFUSED", ignoreCase = true)) "<p style='color:#38bdf8;font-size:13px;'>Proxy gagal/timeout — tekan <b>Ganti IP</b> atau <b>Direct</b> di header atas.</p>" else ""}
                        <p style='color:#888;font-size:12px;word-break:break-all;'>$failedUrl</p>
                        <button onclick="location.reload()" style='background:#b71c1c;color:#ffd700;border:none;padding:10px 20px;border-radius:8px;margin-top:12px;'>Muat Ulang</button>
                        </body></html>
                    """.trimIndent()
                    view?.loadDataWithBaseURL(failedUrl.ifBlank { null }, html, "text/html", "UTF-8", null)
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: android.webkit.RenderProcessGoneDetail?
            ): Boolean {
                val crashed = detail?.didCrash() == true
                val html = """
                    <html><body style='background:#121212;color:#fff;font-family:sans-serif;padding:24px;text-align:center;'>
                    <h3 style='color:#ffd700;'>WebView Terhenti</h3>
                    <p style='color:#ccc;'>Status: ${if (crashed) "Proses crash" else "Dimatikan sistem (OOM)"}</p>
                    <button onclick="location.reload()" style='background:#b71c1c;color:#ffd700;border:none;padding:10px 20px;border-radius:8px;margin-top:12px;'>Muat Ulang</button>
                    </body></html>
                """.trimIndent()
                view?.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (activeVpn != null) {
                    val earlyJs = buildString {
                        append("(function(){try{")
                        if (activeVpn.blockWebRtc) {
                            append("window.RTCPeerConnection=undefined;window.webkitRTCPeerConnection=undefined;window.mozRTCPeerConnection=undefined;")
                        }
                        if (activeVpn.autoMatchLocale) {
                            append("Object.defineProperty(navigator,'language',{get:()=>'$lang'});")
                            append("Object.defineProperty(navigator,'languages',{get:()=>['$lang','en-US','en']});")
                        }
                        append("}catch(e){}})();")
                    }
                    view?.evaluateJavascript(earlyJs, null)
                }
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val spoofingJs = buildString {
                    append("(function() { try { ")
                    if (activeVpn?.autoMatchLocale == true) {
                        append("Object.defineProperty(navigator, 'language', { get: () => '$lang' }); ")
                        append("Object.defineProperty(navigator, 'languages', { get: () => ['$lang', 'en-US', 'en'] }); ")
                        append("const origDTF = Intl.DateTimeFormat; ")
                        append("Intl.DateTimeFormat = function(...args) { ")
                        append("const opts = Object.assign({}, args[1] || {}, { timeZone: '$tz' }); ")
                        append("return new origDTF(args[0] || '$lang', opts); }; ")
                        append("Intl.DateTimeFormat.prototype = origDTF.prototype; ")
                    }
                    if (activeVpn?.blockWebRtc == true) {
                        append("window.RTCPeerConnection = undefined; ")
                        append("window.webkitRTCPeerConnection = undefined; ")
                        append("window.mozRTCPeerConnection = undefined; ")
                        append("if (navigator.mediaDevices) { navigator.mediaDevices.getUserMedia = undefined; } ")
                    }
                    append("} catch (e) {} })();")
                }
                if (activeVpn != null) { view?.evaluateJavascript(spoofingJs, null) }
                onPageFinished(url)
            }
        }

        if (activeVpn?.autoClearOnSwitch == true) {
            try {
                clearCache(true)
                clearFormData()
            } catch (_: Exception) {}
        }

        if (activeVpn != null) {
        if (activeVpn.configText.isNotBlank()) {
            applyProxyIfSupported(activeVpn.configText)
        }
        if (activeVpn.customDns.isNotBlank()) {
            resolveEffectiveDns(activeVpn.customDns)
        }
    }
    if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
        try {
            androidx.webkit.WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
        } catch (_: Exception) {}
    }
    val doLoadUrl = {
        if (activeVpn != null && activeVpn.autoMatchLocale) {
            val headers = mapOf("Accept-Language" to "$lang,en-US;q=0.9,en;q=0.8")
                loadUrl(targetUrl, headers)
            } else {
                loadUrl(targetUrl)
            }
    }
    val savedProxy = AutoProxyStore.proxies.getOrNull(AutoProxyStore.index)
    if (!savedProxy.isNullOrBlank() && androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.PROXY_OVERRIDE)) {
        val pc = androidx.webkit.ProxyController.getInstance()
        val cfg = androidx.webkit.ProxyConfig.Builder().addProxyRule(savedProxy).build()
        pc.setProxyOverride(cfg, java.util.concurrent.Executor { it.run() }) {
            doLoadUrl()
        }
    } else {
        doLoadUrl()
    }
    }
}


fun parseProxyEndpoint(configText: String): Pair<String, String>? {
    val trimmed = configText.trim()
    val match = Regex("^(?:(https?|socks5)://)?([a-zA-Z0-9.-]+):(\\d{2,5})").find(trimmed)
    return if (match != null) {
        val scheme = match.groupValues[1].ifBlank { "http" }.lowercase()
        val hostPort = "${match.groupValues[2]}:${match.groupValues[3]}"
        scheme to hostPort
    } else null
}


fun applyProxyIfSupported(configText: String): String {
    val parsed = parseProxyEndpoint(configText) ?: return "DIRECT"
    val (scheme, hostPort) = parsed
    return try {
        val pcClass = Class.forName("androidx.webkit.ProxyController")
        val pcInstance = pcClass.getMethod("getInstance").invoke(null)
        val cfgBuilderClass = Class.forName("androidx.webkit.ProxyConfig\$Builder")
        val builder = cfgBuilderClass.getDeclaredConstructor().newInstance()
        val addRule = cfgBuilderClass.getMethod("addProxyRule", String::class.java)
        addRule.invoke(builder, "$scheme://$hostPort")
        val proxyConfig = cfgBuilderClass.getMethod("build").invoke(builder)
        val executor = java.util.concurrent.Executor { r -> r.run() }
        val setOverride = pcClass.getMethod(
            "setProxyOverride",
            Class.forName("androidx.webkit.ProxyConfig"),
            java.util.concurrent.Executor::class.java,
            Runnable::class.java
        )
        setOverride.invoke(pcInstance, proxyConfig, executor, Runnable {})
        "PROXY:$scheme://$hostPort"
    } catch (_: Exception) {
        "PARSED:$scheme://$hostPort"
    }
}


fun resolveEffectiveDns(customDns: String): String {
    val trimmed = customDns.trim()
    return when {
        trimmed.isEmpty() -> "SYSTEM"
        trimmed.startsWith("https://", ignoreCase = true) -> "DOH:$trimmed"
        Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(trimmed) -> "DNS:$trimmed"
        else -> "SYSTEM"
    }
}
