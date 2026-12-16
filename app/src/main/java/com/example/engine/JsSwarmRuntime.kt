package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Hosts the local Pure-JavaScript AutoMind Engine inside an offline Android WebView
 * (zero network, zero WASM, zero GPU, zero external inference).
 * Persists and hydrates complete KB snapshots atomically in app-private storage.
 */
class JsSwarmRuntime(context: Context) {

    private val appContext = context.applicationContext
    private val stateFile = File(appContext.filesDir, "automind_kb_state.json")
    private val mutex = Mutex()
    private val readySignal = CompletableDeferred<Unit>()
    private var webView: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun ensureInitialized() {
        if (readySignal.isCompleted) return
        withContext(Dispatchers.Main) {
            if (webView != null) return@withContext
            val wv = WebView(appContext)
            wv.settings.apply {
                javaScriptEnabled = true
                allowFileAccess = true
                allowContentAccess = false
                blockNetworkLoads = true
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
            wv.addJavascriptInterface(object {
                @JavascriptInterface
                fun onReady() {
                    if (!readySignal.isCompleted) {
                        readySignal.complete(Unit)
                    }
                }
            }, "AndroidEngineHost")
            wv.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    // Strictly block any non-asset network calls
                    val url = request?.url?.toString() ?: ""
                    if (!url.startsWith("file:///android_asset/")) {
                        return WebResourceResponse("text/plain", "utf-8", null)
                    }
                    return super.shouldInterceptRequest(view, request)
                }
            }
            webView = wv
            wv.loadUrl("file:///android_asset/engine/index.html")
        }
        readySignal.await()

        // Hydrate persisted Knowledge Base state if present
        val savedJson = withContext(Dispatchers.IO) {
            if (stateFile.exists()) stateFile.readText() else null
        }
        if (!savedJson.isNullOrBlank()) {
            val quoted = JSONObject.quote(savedJson)
            evalRaw("window.AutoMindBridge.importKnowledgeBase($quoted)")
        }
    }

    suspend fun callBridge(jsCall: String): JSONObject {
        ensureInitialized()
        return mutex.withLock {
            val raw = evalRaw(jsCall)
            parseBridgeResult(raw)
        }
    }

    suspend fun persistStateToDisk() {
        val exported = callBridge("window.AutoMindBridge.exportKnowledgeBase()")
        if (exported.optBoolean("ok", false)) {
            val dataObj = exported.optJSONObject("data") ?: return
            withContext(Dispatchers.IO) {
                val tmp = File(appContext.filesDir, "automind_kb_state.tmp")
                tmp.writeText(dataObj.toString())
                tmp.renameTo(stateFile)
            }
        }
    }

    private suspend fun evalRaw(script: String): String = withContext(Dispatchers.Main) {
        val wv = webView ?: throw IllegalStateException("WebView runtime not initialized")
        val deferred = CompletableDeferred<String>()
        wv.evaluateJavascript(script) { value ->
            deferred.complete(value ?: "null")
        }
        val escaped = deferred.await()
        decodeJsStringResult(escaped)
    }

    private fun decodeJsStringResult(raw: String): String {
        if (raw == "null" || raw.isBlank()) return "{}"
        return try {
            // evaluateJavascript returns a JSON-encoded string literal
            JSONObject("{\"v\":$raw}").getString("v")
        } catch (_: Throwable) {
            raw
        }
    }

    private fun parseBridgeResult(jsonText: String): JSONObject {
        return try {
            JSONObject(jsonText)
        } catch (t: Throwable) {
            JSONObject().apply {
                put("ok", false)
                put("error", "Bridge decode error: ${t.message}")
            }
        }
    }
}
