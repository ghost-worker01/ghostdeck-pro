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
    val tz = activeVpn?.timezone ?: "Asia/Tokyo"
    val lang = activeVpn?.language ?: "ja-JP"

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
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val spoofingJs = """
                    (function() {
                      try {
                        Object.defineProperty(navigator, 'language', { get: () => '$lang' });
                        Object.defineProperty(navigator, 'languages', { get: () => ['$lang', 'en-US', 'en'] });
                        const origDTF = Intl.DateTimeFormat;
                        Intl.DateTimeFormat = function(...args) {
                          const opts = Object.assign({}, args[1] || {}, { timeZone: '$tz' });
                          return new origDTF(args[0] || '$lang', opts);
                        };
                        Intl.DateTimeFormat.prototype = origDTF.prototype;
                      } catch (e) {}
                    })();
                """.trimIndent()
                view?.evaluateJavascript(spoofingJs, null)
                onPageFinished(url)
            }
        }

        val headers = mapOf("Accept-Language" to "$lang,en-US;q=0.9,en;q=0.8")
        loadUrl(targetUrl, headers)
    }
}
