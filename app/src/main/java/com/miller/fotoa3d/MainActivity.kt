package com.miller.fotoa3d

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val host = "foto3d.app"
    private lateinit var web: WebView
    private lateinit var updater: Updater
    private val depth by lazy { Depth(applicationContext) }
    private val brain = Executors.newSingleThreadExecutor()
    private val net = Executors.newSingleThreadExecutor()
    private var picker: ValueCallback<Array<Uri>>? = null
    private var ready = false
    private var info: UpdateInfo? = null
    private var apk: File? = null
    @Volatile private var depthOut: ByteArray? = null
    @Volatile private var shared: ByteArray? = null
    @Volatile private var saved: Uri? = null

    private fun js(code: String) = runOnUiThread { web.evaluateJavascript(code, null) }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        updater = Updater(this)
        web = WebView(this)
        web.setBackgroundColor(Color.rgb(0xC9, 0x49, 0x2A))
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = false
        web.settings.textZoom = 100
        web.addJavascriptInterface(Bridge(), "Nativo")
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                if (r.url.host != host) return null
                return when (r.url.path) {
                    "/", "/index.html" -> WebResourceResponse("text/html", "utf-8", assets.open("index.html"))
                    "/tmp/depth" -> bytes(depthOut)
                    "/tmp/shared" -> bytes(shared)
                    else -> WebResourceResponse("text/plain", "utf-8", 404, "No existe", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                }
            }

            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.url.host == host) return false
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, r.url)) }
                return true
            }

            override fun onPageFinished(v: WebView, url: String) {
                ready = true
                if (shared != null) js("window.__shared&&__shared()")
                checkUpdate(false)
            }

            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean {
                recreate()
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                picker?.onReceiveValue(null)
                picker = cb
                val i = Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
                return try {
                    startActivityForResult(Intent.createChooser(i, "Elige una foto"), 1)
                    true
                } catch (e: Exception) {
                    picker = null
                    false
                }
            }
        }
        setContentView(web)
        takeShared(intent)
        web.loadUrl("https://$host/")
    }

    private fun bytes(b: ByteArray?) =
        WebResourceResponse("application/octet-stream", null, ByteArrayInputStream(b ?: ByteArray(0)))

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        takeShared(i)
    }

    /** Recibe una imagen compartida desde Gemini, la galería u otra app. */
    @Suppress("DEPRECATION")
    private fun takeShared(i: Intent?) {
        if (i?.action != Intent.ACTION_SEND) return
        val u = i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: return
        net.execute {
            shared = runCatching { contentResolver.openInputStream(u)?.use { it.readBytes() } }.getOrNull()
            runOnUiThread { if (ready && shared != null) js("window.__shared&&__shared()") }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 1) {
            val u = if (res == RESULT_OK) data?.data else null
            picker?.onReceiveValue(if (u != null) arrayOf(u) else null)
            picker = null
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        moveTaskToBack(true) // conserva el modelo en pantalla
    }

    override fun onResume() {
        super.onResume()
        val f = apk
        if (f != null && updater.canInstall()) {
            apk = null
            updater.install(f)
        }
    }

    override fun onDestroy() {
        brain.shutdown()
        net.shutdown()
        web.destroy()
        super.onDestroy()
    }

    private fun checkUpdate(asked: Boolean) = net.execute {
        try {
            info = updater.check()
            val i = info
            if (i != null) js("window.__upd&&__upd(${i.build},${JSONObject.quote(i.notes)})")
            else if (asked) js("window.__updMsg&&__updMsg('Ya tienes la última versión')")
        } catch (e: Exception) {
            if (asked) js("window.__updMsg&&__updMsg('No hay conexión para buscar')")
        }
    }

    inner class Bridge {
        @JavascriptInterface fun version(): Int = updater.currentBuild

        @JavascriptInterface fun depth(id: Int, b64: String) = brain.execute {
            val ok = try {
                depthOut = depth.run(Base64.decode(b64, Base64.DEFAULT))
                true
            } catch (e: Throwable) {
                android.util.Log.e("Foto3D", "profundidad", e)
                false
            }
            js("window.__dep&&__dep($id,$ok)")
        }

        /** Guarda en la carpeta Descargas. */
        @JavascriptInterface fun save(name: String, b64: String): Boolean = try {
            val v = ContentValues()
            v.put(MediaStore.Downloads.DISPLAY_NAME, name)
            v.put(MediaStore.Downloads.MIME_TYPE, "model/gltf-binary")
            v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Foto a 3D")
            val u = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)!!
            contentResolver.openOutputStream(u)!!.use { it.write(Base64.decode(b64, Base64.DEFAULT)) }
            saved = u
            true
        } catch (e: Exception) {
            false
        }

        @JavascriptInterface fun share() = runOnUiThread {
            val u = saved ?: return@runOnUiThread
            val i = Intent(Intent.ACTION_SEND).setType("model/gltf-binary").putExtra(Intent.EXTRA_STREAM, u)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(i, "Compartir modelo"))
        }

        @JavascriptInterface fun checkUpdate() = this@MainActivity.checkUpdate(true)

        @JavascriptInterface fun update() = net.execute {
            val i = info ?: return@execute
            try {
                val f = updater.download(i) { p -> js("__updMsg('Descargando: $p %')") }
                js("__updMsg('Descarga lista. Acepta la instalación.')")
                runOnUiThread {
                    if (updater.canInstall()) updater.install(f)
                    else {
                        apk = f
                        updater.openInstallPermission()
                    }
                }
            } catch (e: Exception) {
                js("__updMsg('No se pudo descargar. Intenta de nuevo.')")
            }
        }
    }
}
