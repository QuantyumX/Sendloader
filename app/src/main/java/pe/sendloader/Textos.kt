package pe.sendloader

/** Convierte "a=1; b=2" en el archivo de cookies que lee yt-dlp. */
fun cookiesNetscape(dominio: String, cookies: String): String =
    cookies.split(";").map { it.trim() }.filter { it.indexOf('=') > 0 }
        .joinToString("\n", "# Netscape HTTP Cookie File\n", "\n") {
            val (nombre, valor) = it.split("=", limit = 2)
            "$dominio\tTRUE\t/\tTRUE\t0\t$nombre\t$valor"
        }

/** Explica en español un error de yt-dlp. */
fun explicarError(error: String, esInstagram: Boolean, conSesion: Boolean): String {
    fun tiene(vararg claves: String) = claves.any { error.contains(it, ignoreCase = true) }
    return when {
        tiene("No space left") -> "No hay espacio suficiente en el teléfono."
        tiene("resolve host", "name resolution", "No address associated", "Network is unreachable",
            "timed out", "Connection refused", "Connection reset") ->
            "No hay conexión o la red está fallando. Inténtalo de nuevo."
        tiene("Unsupported URL") -> "Este enlace no es compatible."
        tiene("There is no video", "No video formats found") -> "Esta publicación no tiene video."
        tiene("obtain file audio codec") -> "Este video no tiene audio."
        tiene("Requested format is not available") -> "Este video no ofrece ese formato. Prueba con otro."
        esInstagram && tiene("login", "logged-in", "log in", "cookies", "rate-limit", "empty media response",
            "registered users", "401", "403", "429") ->
            if (conSesion) "Instagram no dejó ver este video con tu cuenta. Puede ser privado, " +
                "o quizá debas cerrar sesión y volver a entrar."
            else "Instagram pide iniciar sesión para este video. Toca «Iniciar sesión en Instagram» " +
                "y la descarga seguirá sola."
        tiene("login", "log in", "sign in", "cookies", "private", "NSFW") ->
            "Este video es privado o su red pide iniciar sesión."
        else -> "No se pudo descargar el video."
    }
}

private val MIMES = mapOf(
    "mp4" to "video/mp4", "mkv" to "video/x-matroska", "webm" to "video/webm",
    "mp3" to "audio/mpeg", "wav" to "audio/x-wav",
)

fun tipoMime(extension: String): String = MIMES[extension] ?: "application/octet-stream"

/** Deja un nombre de archivo válido, sin extensión. Vacío si no queda nada. */
fun nombreLimpio(texto: String): String =
    texto.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
        .replace(Regex("\\s+"), " ").trim()
        .replace(Regex("\\.(mp4|mkv|webm|mp3|wav)$", RegexOption.IGNORE_CASE), "")
        .trim(' ', '.').take(80).trim(' ', '.')
