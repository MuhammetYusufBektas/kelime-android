package com.kelime.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader

class MainActivity : Activity() {
    private lateinit var wv: WebView
    private var cb: ValueCallback<Array<Uri>>? = null

    inner class Bridge {
        @JavascriptInterface
        fun setWidget(j: String) {
            Store.save(this@MainActivity, j)
            WordWidget.refresh(this@MainActivity)
        }

        @JavascriptInterface
        fun getPos(): String = Store.pos(this@MainActivity)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.parseColor("#071a3d")
        window.navigationBarColor = Color.parseColor("#0f2a5c")
        wv = WebView(this)
        setContentView(wv)
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.addJavascriptInterface(Bridge(), "Android")
        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                v: WebView, c: ValueCallback<Array<Uri>>, p: FileChooserParams
            ): Boolean {
                cb?.onReceiveValue(null)
                cb = c
                startActivityForResult(
                    Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1
                )
                return true
            }
        }
        wv.loadUrl("https://appassets.androidplatform.net/assets/index.html")
    }

    override fun onActivityResult(rq: Int, rs: Int, d: Intent?) {
        if (rq == 1) {
            val u = d?.data
            cb?.onReceiveValue(if (rs == RESULT_OK && u != null) arrayOf(u) else null)
            cb = null
        } else super.onActivityResult(rq, rs, d)
    }
}
