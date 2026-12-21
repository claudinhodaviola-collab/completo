package com.example.arranjadorlooper

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private var webView: WebView? = null
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val reqPickFile = 1001

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            volumeControlStream = AudioManager.STREAM_MUSIC
            audioManager = getSystemService(AUDIO_SERVICE) as? AudioManager
            requestMediaAudioFocusSafe()

            val wv = WebView(this)
            webView = wv

            wv.isFocusable = true
            wv.isFocusableInTouchMode = true

            wv.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = true
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = true
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }

            wv.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean = false

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    showCrashScreen(RuntimeException("WebView render process encerrou"))
                    return true
                }
            }

            wv.webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                    if (msg?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                        Toast.makeText(
                            this@MainActivity,
                            "JS linha ${msg.lineNumber()}: ${msg.message()}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return true
                }

                override fun onShowFileChooser(
                    view: WebView?,
                    callback: ValueCallback<Array<Uri>>?,
                    params: FileChooserParams?
                ): Boolean {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = callback
                    val acceptTypes = params?.acceptTypes ?: emptyArray()
                    val wantsJson = acceptTypes.any { it.contains("json", ignoreCase = true) }

                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = if (wantsJson) "application/json" else "*/*"
                    }
                    return try {
                        @Suppress("DEPRECATION")
                        startActivityForResult(
                            Intent.createChooser(intent, "Selecionar ficheiro"),
                            reqPickFile
                        )
                        true
                    } catch (_: Exception) {
                        try {
                            val fallback = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "*/*"
                            }
                            @Suppress("DEPRECATION")
                            startActivityForResult(fallback, reqPickFile)
                            true
                        } catch (e: Exception) {
                            fileCallback = null
                            Toast.makeText(
                                this@MainActivity,
                                "Erro ao abrir seletor: ${e.message}",
                                Toast.LENGTH_LONG
                            ).show()
                            false
                        }
                    }
                }
            }

            setContentView(wv)
            wv.loadUrl("file:///android_asset/index.html")
            wv.requestFocus()
        } catch (e: Throwable) {
            showCrashScreen(e)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reqPickFile) return
        val cb = fileCallback
        fileCallback = null
        if (cb == null) return

        if (resultCode != RESULT_OK || data == null) {
            cb.onReceiveValue(null)
            return
        }
        val uri = data.data
        cb.onReceiveValue(if (uri != null) arrayOf(uri) else null)
    }

    private fun requestMediaAudioFocusSafe() {
        try {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(true)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        } catch (_: Throwable) {
        }
    }

    private fun showCrashScreen(e: Throwable) {
        val scroll = ScrollView(this)
        val tv = TextView(this).apply {
            setBackgroundColor(Color.parseColor("#18181b"))
            setTextColor(Color.parseColor("#fca5a5"))
            setPadding(32, 48, 32, 48)
            textSize = 14f
            text = "Erro ao abrir:\n${e::class.java.simpleName}: ${e.message}\n\n${e.stackTraceToString()}"
        }
        scroll.addView(tv)
        setContentView(scroll)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val wv = webView
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
        webView?.resumeTimers()
        requestMediaAudioFocusSafe()
    }

    override fun onPause() {
        webView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            }
        } catch (_: Throwable) {
        }
        webView?.destroy()
        webView = null
        super.onDestroy()
    }
}
