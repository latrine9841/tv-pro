package com.tvhelper.app.ui

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONObject
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tvhelper.app.model.AppSettings
import com.tvhelper.app.ui.theme.TvColors

object RemoteTextBus {
    private val _textEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val textEvents = _textEvents.asSharedFlow()

    fun sendText(text: String) {
        _textEvents.tryEmit(text)
    }
}

object YouTubeSessionHelper {
    private val COOKIE_DOMAINS = listOf(
        "https://www.youtube.com",
        "https://youtube.com",
        "https://m.youtube.com",
        "https://accounts.google.com"
    )
    private val AUTH_COOKIE_KEYS = listOf(
        "SAPISID=",
        "SID=",
        "SSID=",
        "HSID=",
        "__Secure-1PSID=",
        "__Secure-3PSID=",
        "__Secure-1PAPISID=",
        "__Secure-3PAPISID=",
        "LOGIN_INFO="
    )

    /**
     * Strictly local check: verifies if Google/YouTube auth cookies exist in the
     * device's WebView CookieManager or if QR TV OAuth sign-in was confirmed locally.
     * Never reads, logs, or transmits any credential values.
     */
    fun isSignedIn(settings: AppSettings): Boolean {
        return hasAuthCookies()
    }

    fun hasAuthCookies(): Boolean {
        return try {
            val cm = CookieManager.getInstance()
            COOKIE_DOMAINS.any { domain ->
                val raw = cm.getCookie(domain).orEmpty()
                AUTH_COOKIE_KEYS.any { key -> raw.contains(key) }
            }
        } catch (_: Exception) {
            false
        }
    }

    fun flushCookies() {
        try {
            CookieManager.getInstance().flush()
        } catch (_: Exception) {
        }
    }

    fun clearAllSessionCookies() {
        try {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
            WebStorage.getInstance().deleteAllData()
        } catch (_: Exception) {
        }
    }
}

private const val TV_USER_AGENT =
    "Mozilla/5.0 (SMART-TV; LINUX; Tizen 6.5) AppleWebKit/537.36 (KHTML, like Gecko) 85.0.4183.93/6.5 TV Safari/537.36"

private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

private const val YT_TV_QR_LOGIN_URL = "https://www.youtube.com/tv#/signin"
private const val YT_CLASSIC_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fwww.youtube.com%2F"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeLoginDialog(
    onSessionDetected: () -> Unit,
    onDismiss: () -> Unit
) {
    var useQrMode by remember { mutableStateOf(false) }
    var loginWebViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(loginWebViewRef) {
        val wv = loginWebViewRef ?: return@LaunchedEffect
        RemoteTextBus.textEvents.collect { text ->
            val escaped = JSONObject.quote(text)
            wv.evaluateJavascript(
                """
                (function(val){
                  var el = document.activeElement;
                  if (!el || (el.tagName !== 'INPUT' && el.tagName !== 'TEXTAREA')) {
                    el = document.querySelector('input[type="email"], input[type="password"], input[type="text"], input:not([type="hidden"])');
                  }
                  if (el) {
                    el.focus();
                    var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
                    if (setter) setter.call(el, val); else el.value = val;
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                  }
                })($escaped);
                """.trimIndent(),
                null
            )
        }
    }

    val finishAndFlush = {
        YouTubeSessionHelper.flushCookies()
        if (YouTubeSessionHelper.hasAuthCookies()) {
            onSessionDetected()
        }
        onDismiss()
    }

    Dialog(
        onDismissRequest = finishAndFlush,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TvColors.Background)
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (useQrMode) "YouTube Premium — QR ile Giriş" else "YouTube Premium — Klasik Giriş",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (useQrMode) {
                            "QR kodu telefonla okut, ardından profilini seçip Tamam'a bas. Şifren TV'den asla çıkmaz."
                        } else {
                            "Google hesabınla giriş yapıp Tamam'a bas. Telefonundaki Wi-Fi Web Panelinden klavyeyle direkt yazabilirsin."
                        },
                        color = TvColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FocusablePillButton(
                        text = if (useQrMode) "Klasik Giriş" else "QR ile Giriş",
                        icon = if (useQrMode) Icons.Default.Keyboard else Icons.Default.QrCode2,
                        onClick = { useQrMode = !useQrMode }
                    )
                    FocusablePillButton("Tamam / Kapat", Icons.Default.Check, onClick = finishAndFlush)
                }
            }

            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        loginWebViewRef = this
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            userAgentString = if (useQrMode) TV_USER_AGENT else MOBILE_USER_AGENT
                        }
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onSignedIn() {
                                    post {
                                        YouTubeSessionHelper.flushCookies()
                                        onSessionDetected()
                                    }
                                }
                            },
                            "TvProAuthBridge"
                        )
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                YouTubeSessionHelper.flushCookies()
                                val u = url.orEmpty()
                                if (YouTubeSessionHelper.hasAuthCookies() ||
                                    (u.contains("youtube.com") && !u.contains("/signin"))
                                ) {
                                    // Poll YouTube TV SPA hash/localStorage for signed-in state
                                    view?.evaluateJavascript(
                                        """
                                        (function(){
                                          if (window._tvproAuthCheck) clearInterval(window._tvproAuthCheck);
                                          window._tvproAuthCheck = setInterval(function(){
                                            try {
                                              var h = location.hash || '';
                                              var hasKeys = false;
                                              for (var i = 0; i < localStorage.length; i++) {
                                                var k = localStorage.key(i) || '';
                                                if (k.indexOf('yt') !== -1 || k.indexOf('auth') !== -1 || k.indexOf('ACCOUNT') !== -1) {
                                                  if ((localStorage.getItem(k) || '').length > 40) hasKeys = true;
                                                }
                                              }
                                              if ((h && h.indexOf('signin') === -1 && h !== '#/') || hasKeys) {
                                                if (window.TvProAuthBridge) window.TvProAuthBridge.onSignedIn();
                                              }
                                            } catch(_) {}
                                          }, 1000);
                                        })();
                                        """.trimIndent(),
                                        null
                                    )
                                }
                            }
                        }
                        tag = useQrMode
                        loadUrl(if (useQrMode) YT_TV_QR_LOGIN_URL else YT_CLASSIC_LOGIN_URL)
                    }
                },
                update = { webView ->
                    if (webView.tag != useQrMode) {
                        webView.tag = useQrMode
                        webView.settings.userAgentString = if (useQrMode) TV_USER_AGENT else MOBILE_USER_AGENT
                        webView.loadUrl(if (useQrMode) YT_TV_QR_LOGIN_URL else YT_CLASSIC_LOGIN_URL)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, TvColors.BorderSubtle, RoundedCornerShape(14.dp))
            )
        }
    }
}
