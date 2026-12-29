package pe.sendloader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextosTest {
    private val pideSesion = "ERROR: [Instagram] X: Requested content is not available, " +
        "rate-limit reached or login required. Use --cookies"

    @Test fun cookiesConIgualEnElValor() = assertEquals(
        "# Netscape HTTP Cookie File\n" +
            ".instagram.com\tTRUE\t/\tTRUE\t0\tsessionid\t1%3Aab==\n" +
            ".instagram.com\tTRUE\t/\tTRUE\t0\tcsrftoken\tx\n",
        cookiesNetscape(".instagram.com", "sessionid=1%3Aab==; csrftoken=x; suelta"))

    @Test fun instagramSinSesion() =
        assertTrue(explicarError(pideSesion, true, false).contains("Toca «Iniciar sesión"))

    @Test fun instagramConSesion() =
        assertTrue(explicarError(pideSesion, true, true).contains("con tu cuenta"))

    @Test fun otraRed() = assertEquals("No se pudo descargar el video.", explicarError("ERROR: raro", false, false))

    @Test fun sinConexion() = assertTrue(
        explicarError("Failed to resolve host; login", true, false).startsWith("No hay conexión"))
}
