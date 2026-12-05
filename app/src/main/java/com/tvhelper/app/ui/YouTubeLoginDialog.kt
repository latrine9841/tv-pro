package com.tvhelper.app.ui

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.tvhelper.app.ui.theme.TvColors

object YouTubeSessionHelper {
    /**
     * Strictly local check: only checks whether standard Google/YouTube auth cookie names
     * exist in this device's WebView CookieManager. Never reads, logs, or transmits values.
     */
    fun isSignedIn(): Boolean {
        return try {
            val cookies = CookieManager.getInstance().getCookie("https://www.youtube.com").orEmpty()
            cookies.contains("SAPISID=") || cookies.contains("SID=") || cookies.contains("LOGIN_INFO=")
        } catch (_: Exception) {
            false
        }
    }

    fun clearAllSessionCookies() {
        try {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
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

/**
 * Opens YouTube's official TV QR sign-in (with fallback to classic Google sign-in)
 * strictly inside the local TV WebView. TV PRO never reads, logs, stores, or transmits
 * any credentials or cookies.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeLoginDialog(onDismiss: () -> Unit) {
    var useQrMode by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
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
                            "Aşağıdaki ekrandan Giriş Yap → QR kodu telefonla okut. Şifren TV'den dışarı asla çıkmaz."
                        } else {
                            "Google hesabınla giriş yapıp Tamam'a bas. TV PRO hiçbir verini okumaz."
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
                    FocusablePillButton("Tamam / Kapat", Icons.Default.Check, onClick = onDismiss)
                }
            }

            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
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
                        webChromeClient = WebChromeClient()
                        webViewClient = WebViewClient()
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
