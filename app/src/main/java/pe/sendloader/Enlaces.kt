package pe.sendloader

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder

/** Los enlaces cortos que da la app de Facebook al compartir. */
fun esEnlaceCorto(url: String): Boolean {
    val u = runCatching { URI(url) }.getOrNull() ?: return false
    val host = u.host.orEmpty().lowercase()
    return host == "fb.watch" ||
        (host == "facebook.com" || host.endsWith(".facebook.com")) && u.path.orEmpty().startsWith("/share/")
}

/** Si Facebook manda a su página de entrada, el video está en "next". */
fun destinoReal(url: String): String {
    val u = runCatching { URI(url) }.getOrNull() ?: return url
    if (!u.path.orEmpty().startsWith("/login")) return url
    val siguiente = u.rawQuery.orEmpty().split("&").firstOrNull { it.startsWith("next=") } ?: return url
    return URLDecoder.decode(siguiente.removePrefix("next="), "UTF-8")
}

/** Sigue las redirecciones de un enlace corto. Si algo falla, devuelve el original. */
fun resolverEnlace(url: String, navegador: String): String {
    if (!esEnlaceCorto(url)) return url
    return runCatching {
        var actual = url
        repeat(5) {
            if (!esEnlaceCorto(actual)) return@runCatching actual
            val conexion = URL(actual).openConnection() as HttpURLConnection
            try {
                conexion.instanceFollowRedirects = false
                conexion.connectTimeout = 10_000
                conexion.readTimeout = 10_000
                conexion.setRequestProperty("User-Agent", navegador)
                val salto = conexion.getHeaderField("Location") ?: return@runCatching url
                actual = destinoReal(URL(URL(actual), salto).toString())
            } finally {
                conexion.disconnect()
            }
        }
        if (esEnlaceCorto(actual)) url else actual
    }.getOrDefault(url)
}
