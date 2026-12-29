package pe.sendloader

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView

/** Página oficial de Instagram. La app no ve la contraseña: solo usa la sesión que queda en el teléfono. */
class SesionInstagram : Activity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val m = (12 * resources.displayMetrics.density).toInt()
        val direccion = TextView(this).apply { setPadding(m, m, m, m) }
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.userAgentString = navegador(context)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, pedido: WebResourceRequest) =
                    pedido.url.scheme != "https"

                override fun doUpdateVisitedHistory(v: WebView, url: String?, recarga: Boolean) = revisar(url)
                override fun onPageFinished(v: WebView, url: String?) = revisar(url)

                private fun revisar(url: String?) {
                    direccion.text = url?.substringBefore('?')
                    if (!isFinishing && abierta()) {
                        CookieManager.getInstance().flush()
                        setResult(RESULT_OK)
                        finish()
                    }
                }
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(direccion)
            addView(web, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        })
        web.loadUrl("${SITIO}accounts/login/")
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    companion object {
        private const val SITIO = "https://www.instagram.com/"

        fun cookies(): String = CookieManager.getInstance().getCookie(SITIO).orEmpty()

        fun abierta() = cookies().split(";").any { it.trim().matches(Regex("sessionid=.+")) }

        fun cerrar() {
            CookieManager.getInstance().apply {
                removeAllCookies(null)
                flush()
            }
            WebStorage.getInstance().deleteAllData()
        }

        /** El mismo navegador para entrar y para descargar, así Instagram no ve dos distintos. */
        fun navegador(contexto: Context): String =
            WebSettings.getDefaultUserAgent(contexto).replace("; wv", "")
    }
}
