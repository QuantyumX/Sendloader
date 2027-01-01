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

    @Test fun nombres() {
        assertEquals("Mi video a b", nombreLimpio("  Mi video: a/b.MP4 "))
        assertEquals("canción ñ 1.5", nombreLimpio("canción ñ 1.5"))
        assertEquals("", nombreLimpio(" ../ "))
        assertEquals(80, nombreLimpio("x".repeat(200)).length)
    }

    @Test fun enlacesCortosDeFacebook() {
        assertTrue(esEnlaceCorto("https://www.facebook.com/share/r/1AbC/?mibextid=x"))
        assertTrue(esEnlaceCorto("https://fb.watch/abc/"))
        assertTrue(!esEnlaceCorto("https://www.facebook.com/reel/123"))
        assertTrue(!esEnlaceCorto("https://malfacebook.com/share/r/1"))
        assertEquals("https://www.facebook.com/reel/123/?a=b",
            destinoReal("https://www.facebook.com/login/?next=https%3A%2F%2Fwww.facebook.com%2Freel%2F123%2F%3Fa%3Db&x=1"))
    }
}
