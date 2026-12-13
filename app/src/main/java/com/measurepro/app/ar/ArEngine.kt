package com.measurepro.app.ar

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.google.ar.core.Anchor
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Coordinates2d
import com.google.ar.core.DepthPoint
import com.google.ar.core.Frame
import com.google.ar.core.HitResult
import com.google.ar.core.Plane
import com.google.ar.core.Point
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableApkTooOldException
import com.google.ar.core.exceptions.UnavailableArcoreNotInstalledException
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException
import com.google.ar.core.exceptions.UnavailableSdkTooOldException
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.ConcurrentLinkedQueue
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class ArUiState(
    val tracking: Boolean = false,
    val message: String? = null,
    val reticleHit: Boolean = false,
    val reticleWorld: FloatArray? = null,
    val cameraPos: FloatArray? = null,
    val points: List<FloatArray> = emptyList(),
    val screen: List<Offset?> = emptyList(),
    val hitKind: String? = null,
    val depthActive: Boolean = false
)

/** Создаёт и ведёт сессию ARCore. Все ошибки совместимости возвращаются текстом. */
class ArSessionController(private val activity: Activity) {
    var engine by mutableStateOf<ArEngine?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private var userRequestedInstall = true

    fun onResume() {
        if (engine == null && error == null) {
            try {
                val status = ArCoreApk.getInstance().requestInstall(activity, userRequestedInstall)
                if (status == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                    userRequestedInstall = false
                    return
                }
                val session = Session(activity)
                val config = Config(session)
                config.updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                config.planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
                config.focusMode = Config.FocusMode.AUTO
                if (session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
                    config.depthMode = Config.DepthMode.AUTOMATIC
                }
                session.configure(config)
                engine = ArEngine(activity, session, config.depthMode == Config.DepthMode.AUTOMATIC)
            } catch (e: UnavailableUserDeclinedInstallationException) {
                error = "Установка «Google Play Services for AR» отклонена."
            } catch (e: UnavailableDeviceNotCompatibleException) {
                error = "Это устройство не поддерживает ARCore."
            } catch (e: UnavailableArcoreNotInstalledException) {
                error = "Не установлены «Google Play Services for AR»."
            } catch (e: UnavailableApkTooOldException) {
                error = "Обновите «Google Play Services for AR»."
            } catch (e: UnavailableSdkTooOldException) {
                error = "Версия приложения устарела для установленного ARCore."
            } catch (e: Exception) {
                error = "Не удалось запустить AR: " + (e.message ?: e.javaClass.simpleName)
            }
        }
        engine?.resume()?.let { error = it }
    }

    fun onPause() { engine?.pause() }
    fun close() { engine?.close() }
}

class ArEngine(
    private val context: Context,
    val session: Session,
    val depthActive: Boolean
) : GLSurfaceView.Renderer {

    private enum class Cmd { ADD, UNDO, RESET }

    private val commands = ConcurrentLinkedQueue<Cmd>()
    private val anchors = ArrayList<Anchor>()
    private val background = BackgroundRenderer()
    private val _state = MutableStateFlow(ArUiState(depthActive = depthActive))
    val state: StateFlow<ArUiState> = _state

    @Volatile private var width = 1
    @Volatile private var height = 1
    @Volatile private var geometryDirty = true
    @Volatile private var closed = false
    private var resumed = false
    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)

    fun addPoint() { commands.add(Cmd.ADD) }
    fun undo() { commands.add(Cmd.UNDO) }
    fun reset() { commands.add(Cmd.RESET) }

    fun resume(): String? {
        if (closed || resumed) return null
        return try {
            session.resume()
            glView.onResume()
            resumed = true
            null
        } catch (e: CameraNotAvailableException) {
            "Камера недоступна: закройте другие приложения, которые её используют."
        } catch (e: SecurityException) {
            "Нет доступа к камере."
        } catch (e: Exception) {
            "Не удалось запустить AR: " + (e.message ?: e.javaClass.simpleName)
        }
    }

    fun pause() {
        if (!resumed) return
        resumed = false
        glView.onPause()
        session.pause()
    }

    fun close() {
        if (closed) return
        pause()
        closed = true
        session.close()
    }

    val glView: GLSurfaceView = GLSurfaceView(context).apply {
        preserveEGLContextOnPause = true
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(this@ArEngine)
        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        setWillNotDraw(false)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        background.create()
        session.setCameraTextureName(background.textureId)
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        GLES20.glViewport(0, 0, w, h)
        width = w
        height = h
        geometryDirty = true
    }

    private fun displayRotation(): Int {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        return dm.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
    }

    private fun project(p: FloatArray): Offset? {
        val inV = floatArrayOf(p[0], p[1], p[2], 1f)
        val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, vp, 0, inV, 0)
        if (out[3] <= 0f) return null
        val nx = out[0] / out[3]
        val ny = out[1] / out[3]
        return Offset((nx * 0.5f + 0.5f) * width, (1f - (ny * 0.5f + 0.5f)) * height)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (closed) return
        if (geometryDirty) {
            session.setDisplayGeometry(displayRotation(), width, height)
            geometryDirty = false
        }
        val frame: Frame = try {
            session.update()
        } catch (e: Exception) {
            return
        }
        background.draw(frame)

        val camera = frame.camera
        val tracking = camera.trackingState == TrackingState.TRACKING

        var hit: HitResult? = null
        var kind: String? = null
        if (tracking) {
            for (h in frame.hitTest(width / 2f, height / 2f)) {
                val t = h.trackable
                val k: String? = when {
                    t is Plane && t.isPoseInPolygon(h.hitPose) -> "плоскость"
                    t is DepthPoint -> "глубина"
                    t is Point && t.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL -> "ключевая точка"
                    else -> null
                }
                if (k != null) { hit = h; kind = k; break }
            }
        }

        while (true) {
            val c = commands.poll() ?: break
            when (c) {
                Cmd.ADD -> if (hit != null && anchors.size < 3) {
                    try { anchors.add(hit.createAnchor()) } catch (e: Exception) { /* потеряно отслеживание */ }
                }
                Cmd.UNDO -> if (anchors.isNotEmpty()) anchors.removeAt(anchors.size - 1).detach()
                Cmd.RESET -> { anchors.forEach { it.detach() }; anchors.clear() }
            }
        }

        camera.getProjectionMatrix(proj, 0, 0.05f, 50f)
        camera.getViewMatrix(view, 0)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        val pts = anchors.map { it.pose.translation }
        val message: String? = when {
            !tracking -> when (camera.trackingFailureReason) {
                TrackingFailureReason.INSUFFICIENT_LIGHT -> "Слишком темно — включите свет"
                TrackingFailureReason.EXCESSIVE_MOTION -> "Слишком быстрое движение — двигайте медленнее"
                TrackingFailureReason.INSUFFICIENT_FEATURES -> "Мало деталей — наведите на текстурную поверхность"
                TrackingFailureReason.CAMERA_UNAVAILABLE -> "Камера недоступна"
                else -> "Определение положения… медленно перемещайте телефон"
            }
            hit == null -> "Наведите перекрестие на поверхность (нужны текстура и свет)"
            else -> null
        }
        _state.value = ArUiState(
            tracking = tracking,
            message = message,
            reticleHit = hit != null,
            reticleWorld = hit?.hitPose?.translation,
            cameraPos = if (tracking) camera.pose.translation else null,
            points = pts,
            screen = pts.map { project(it) },
            hitKind = kind,
            depthActive = depthActive
        )
    }
}

class BackgroundRenderer {
    var textureId = -1
        private set
    private var program = 0
    private var posLoc = 0
    private var texLoc = 0
    private var samplerLoc = 0
    private val quadCoords: FloatBuffer = direct(floatArrayOf(-1f, -1f, -1f, 1f, 1f, -1f, 1f, 1f))
    private val texCoords: FloatBuffer =
        ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    fun create() {
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        textureId = tex[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)

        val vs = compile(GLES20.GL_VERTEX_SHADER,
            "attribute vec4 a_Position;\nattribute vec2 a_TexCoord;\nvarying vec2 v_TexCoord;\n" +
                "void main(){ gl_Position = a_Position; v_TexCoord = a_TexCoord; }")
        val fs = compile(GLES20.GL_FRAGMENT_SHADER,
            "#extension GL_OES_EGL_image_external : require\nprecision mediump float;\n" +
                "varying vec2 v_TexCoord;\nuniform samplerExternalOES sTexture;\n" +
                "void main(){ gl_FragColor = texture2D(sTexture, v_TexCoord); }")
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        posLoc = GLES20.glGetAttribLocation(program, "a_Position")
        texLoc = GLES20.glGetAttribLocation(program, "a_TexCoord")
        samplerLoc = GLES20.glGetUniformLocation(program, "sTexture")
    }

    fun draw(frame: Frame) {
        if (frame.hasDisplayGeometryChanged()) {
            quadCoords.position(0)
            texCoords.position(0)
            frame.transformCoordinates2d(
                Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, quadCoords,
                Coordinates2d.TEXTURE_NORMALIZED, texCoords
            )
        }
        if (frame.timestamp == 0L) return
        quadCoords.position(0)
        texCoords.position(0)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glUniform1i(samplerLoc, 0)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, quadCoords)
        GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 0, texCoords)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glEnableVertexAttribArray(texLoc)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(texLoc)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }
}

private fun direct(a: FloatArray): FloatBuffer {
    val b = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    b.put(a)
    b.position(0)
    return b
}
