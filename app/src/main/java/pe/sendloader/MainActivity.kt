package pe.sendloader

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.content.FileProvider
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : Activity() {
    // 0 significa sin límite: la mejor que ofrezca la red
    private val calidades = listOf(0, 1080, 720, 480, 360)
    private val formatos = listOf("mp4", "mkv", "webm")
    private lateinit var enlace: EditText
    private lateinit var calidad: Spinner
    private lateinit var formato: Spinner
    private lateinit var barra: ProgressBar
    private lateinit var estado: TextView
    private lateinit var boton: Button
    private lateinit var actualizar: Button
    private lateinit var sesion: Button

    private var tarea: String? = null
    @Volatile private var cancelada: String? = null
    private var video: File? = null
    private var visible = false
    private var compartirPendiente = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val caja = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val m = (20 * resources.displayMetrics.density).toInt()
            setPadding(m, m, m, m)
        }
        val dp = resources.displayMetrics.density
        val cabecera = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(context).apply { setImageResource(R.drawable.logo) },
                LinearLayout.LayoutParams((44 * dp).toInt(), (44 * dp).toInt()))
            addView(TextView(context).apply {
                text = "Sendloader"
                textSize = 22f
                setTypeface(typeface, Typeface.BOLD)
                setPadding((12 * dp).toInt(), 0, 0, 0)
            })
        }
        enlace = EditText(this).apply {
            hint = "Pega o comparte un enlace"
            maxLines = 3
        }
        calidad = selector("calidad", calidades.map { if (it == 0) "Máxima" else "${it}p" })
        formato = selector("formato", listOf("MP4", "MKV", "WebM"))
        barra = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        estado = TextView(this)
        boton = Button(this).apply { text = "Descargar y compartir" }
        actualizar = Button(this).apply { text = "Actualizar descargador" }
        sesion = Button(this)

        listOf(cabecera, enlace, fila("Calidad", calidad), fila("Formato", formato), barra, estado, boton, actualizar, sesion).forEach { caja.addView(it) }
        setContentView(ScrollView(this).apply { addView(caja) })

        boton.setOnClickListener {
            val id = tarea
            when {
                id != null -> {
                    cancelada = id
                    YoutubeDL.getInstance().destroyProcessById(id)
                    mostrar("Cancelando...")
                }
                else -> descargar()
            }
        }
        actualizar.setOnClickListener { actualizarMotor() }
        sesion.setOnClickListener {
            if (SesionInstagram.abierta()) {
                SesionInstagram.cerrar()
                sesion.text = "Iniciar sesión en Instagram"
                mostrar("Sesión de Instagram cerrada.")
            } else {
                @Suppress("DEPRECATION")
                startActivityForResult(Intent(this, SesionInstagram::class.java), PEDIR_SESION)
            }
        }

        if (intent.action == Intent.ACTION_SEND) {
            enlace.setText(extraerUrl(intent.getStringExtra(Intent.EXTRA_TEXT)) ?: "")
        }
    }

    /** Lista desplegable que recuerda la última opción. La primera es la predeterminada. */
    private fun selector(clave: String, opciones: List<String>): Spinner {
        val prefs = getPreferences(MODE_PRIVATE)
        return Spinner(this).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, opciones).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(prefs.getInt(clave, 0).coerceIn(opciones.indices))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, posicion: Int, id: Long) {
                    prefs.edit().putInt(clave, posicion).apply()
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
    }

    private fun fila(titulo: String, control: View) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = (48 * resources.displayMetrics.density).toInt()
        addView(TextView(context).apply { text = titulo },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(control, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f))
    }

    private fun extraerUrl(texto: String?): String? =
        texto?.let { Regex("https?://\\S+").find(it)?.value }

    private fun prepararMotor() {
        YoutubeDL.getInstance().init(applicationContext)
        FFmpeg.getInstance().init(applicationContext)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(pedido: Int, resultado: Int, datos: Intent?) {
        if (pedido != PEDIR_SESION || resultado != RESULT_OK) return
        val url = extraerUrl(enlace.text.toString())
        if (tarea == null && url != null && esInstagram(url)) descargar()
        else mostrar("Sesión de Instagram iniciada.")
    }

    private fun esInstagram(url: String) =
        Uri.parse(url).host.orEmpty().let { it == "instagram.com" || it.endsWith(".instagram.com") }

    /** Muestra un mensaje. Si hay detalle técnico, aparece al tocarlo. */
    private fun mostrar(texto: String, detalle: String? = null) {
        estado.text = if (detalle == null) texto else "$texto\n\nToca aquí para ver el detalle."
        estado.setOnClickListener(if (detalle == null) null else View.OnClickListener { mostrar(detalle) })
    }

    /** Las redes cambian seguido: un descargador viejo deja de funcionar. Devuelve true si cambió. */
    private fun ponerAlDia(): Boolean {
        val cambio = YoutubeDL.getInstance()
            .updateYoutubeDL(applicationContext, YoutubeDL.UpdateChannel.STABLE)
        getPreferences(MODE_PRIVATE).edit().putLong("actualizado", System.currentTimeMillis()).apply()
        return cambio == YoutubeDL.UpdateStatus.DONE
    }

    private fun descargar() {
        val url = extraerUrl(enlace.text.toString())
        if (url == null) {
            mostrar("No encuentro un enlace válido.")
            return
        }
        val limite = calidades[calidad.selectedItemPosition]
        val tipo = formatos[formato.selectedItemPosition]
        val id = UUID.randomUUID().toString()
        tarea = id
        video = null
        compartirPendiente = false
        boton.text = "Cancelar"
        actualizar.isEnabled = false
        sesion.isEnabled = false
        barra.visibility = View.VISIBLE
        barra.isIndeterminate = true
        mostrar("Preparando... (la primera vez tarda más)")

        val instagram = esInstagram(url)
        val cookies = File(cacheDir, "cookies-$id.txt")
        thread {
            val resultado = runCatching {
                prepararMotor()
                val ultima = getPreferences(MODE_PRIVATE).getLong("actualizado", 0)
                val reciente = System.currentTimeMillis() - ultima < 24 * 60 * 60 * 1000
                // Sin conexión con GitHub se sigue con el descargador que haya
                if (!reciente) runCatching { ponerAlDia() }
                val raiz = File(cacheDir, "videos")
                // Borra descargas de hace más de un día
                val ayer = System.currentTimeMillis() - 24 * 60 * 60 * 1000
                raiz.listFiles()?.filter { it.lastModified() < ayer }?.forEach { it.deleteRecursively() }
                val carpeta = File(raiz, id).apply { mkdirs() }

                val pedido = YoutubeDLRequest(url).apply {
                    addOption("--no-playlist")
                    addOption("--no-mtime")
                    addOption("-N", "4")
                    val res = if (limite == 0) "res" else "res:$limite"
                    if (tipo == "webm") {
                        // WebM no admite H.264: si la red no ofrece WebM, se entrega MP4
                        addOption("-f", "bv*[ext=webm]+ba[ext=webm]/b[ext=webm]/bv*+ba/b")
                        addOption("-S", "$res,fps")
                        addOption("--merge-output-format", "webm/mp4")
                        addOption("--remux-video", "webm>webm/mp4")
                    } else {
                        addOption("-f", "bv*+ba/b")
                        addOption("-S", "$res,fps,vcodec:h264,acodec:aac")
                        addOption("--merge-output-format", tipo)
                        addOption("--remux-video", tipo)
                    }
                    if (instagram && SesionInstagram.abierta()) {
                        cookies.writeText(cookiesNetscape(".instagram.com", SesionInstagram.cookies()))
                        addOption("--cookies", cookies.absolutePath)
                        addOption("--user-agent", SesionInstagram.navegador(applicationContext))
                    }
                    addOption("-o", "${carpeta.absolutePath}/video_%(id).50s.%(ext)s")
                }
                fun ejecutar() = YoutubeDL.getInstance().execute(pedido, id) { avance, _, _ ->
                    runOnUiThread {
                        if (tarea == id && avance >= 0) {
                            barra.isIndeterminate = false
                            barra.progress = avance.toInt()
                            mostrar("Descargando ${avance.toInt()}%")
                        }
                    }
                }
                check(cancelada != id)
                try {
                    ejecutar()
                } catch (e: YoutubeDLException) {
                    // Quizá salió una versión nueva hoy: si la hay, se intenta una vez más
                    if (cancelada == id || !reciente || !runCatching { ponerAlDia() }.getOrDefault(false)) throw e
                    check(cancelada != id)
                    ejecutar()
                }
                carpeta.listFiles()?.filter { it.extension in formatos }?.maxByOrNull { it.length() }
                    ?: error("No se generó ningún video.")
            }
            cookies.delete()
            runOnUiThread { terminar(resultado, tipo, id, instagram) }
        }
    }

    private fun terminar(resultado: Result<File>, tipo: String, id: String, instagram: Boolean) {
        tarea = null
        barra.visibility = View.GONE
        actualizar.isEnabled = true
        sesion.isEnabled = true
        boton.text = "Descargar y compartir"
        resultado.onSuccess {
            video = it
            val aviso = if (it.extension == tipo) ""
                else " Esta red no ofrece ${tipo.uppercase()}, así que se guardó en ${it.extension.uppercase()}."
            mostrar("Listo (${it.length() / 1_000_000} MB).$aviso")
            if (visible) compartir() else compartirPendiente = true
        }.onFailure {
            val error = it.message.orEmpty()
            if (cancelada == id || it is YoutubeDL.CanceledException) mostrar("Cancelado.")
            else mostrar(explicarError(error, instagram, SesionInstagram.abierta()), error.takeLast(600))
        }
    }

    private fun compartir() {
        val archivo = video ?: return
        compartirPendiente = false
        val uri = FileProvider.getUriForFile(this, "$packageName.archivos", archivo)
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = when (archivo.extension) {
                "mkv" -> "video/x-matroska"
                "webm" -> "video/webm"
                else -> "video/mp4"
            }
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(archivo.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(envio, "Enviar video"))
    }

    private fun actualizarMotor() {
        boton.isEnabled = false
        actualizar.isEnabled = false
        sesion.isEnabled = false
        mostrar("Actualizando...")
        thread {
            val resultado = runCatching {
                prepararMotor()
                ponerAlDia()
            }
            runOnUiThread {
                boton.isEnabled = true
                actualizar.isEnabled = true
                sesion.isEnabled = true
                if (resultado.isSuccess) mostrar("Descargador al día.")
                else mostrar("No se pudo actualizar. Revisa tu conexión.",
                    resultado.exceptionOrNull()?.message)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        visible = true
        sesion.text = if (SesionInstagram.abierta()) "Cerrar sesión de Instagram"
            else "Iniciar sesión en Instagram"
        if (compartirPendiente) compartir()
    }

    override fun onPause() {
        visible = false
        super.onPause()
    }

    override fun onDestroy() {
        tarea?.let { YoutubeDL.getInstance().destroyProcessById(it) }
        super.onDestroy()
    }

    private companion object {
        const val PEDIR_SESION = 1
    }
}
