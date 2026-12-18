package com.floorplanpro.app

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.google.ar.core.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

private fun floatBuffer(values: FloatArray): FloatBuffer =
    ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder())
        .asFloatBuffer().apply { put(values); position(0) }

/** GL markers are drawn in the same surface as the camera, so they cannot hide behind GLSurfaceView. */
private class FloorArRenderer(
    private val activity: Activity,
    private val onCapture: (FloatArray) -> Unit,
    private val onStatus: (String) -> Unit
) : GLSurfaceView.Renderer {
    private var session: Session? = null
    private var cameraTexture = 0
    private var cameraProgram = 0
    private var markerProgram = 0
    private var cameraPosition = 0
    private var cameraUv = 0
    private var cameraSampler = 0
    private var markerPosition = 0
    private var markerColor = 0
    private var markerSize = 0
    private var screenWidth = 1
    private var screenHeight = 1
    private var uvValid = false
    private val tap = AtomicReference<Pair<Float, Float>?>(null)
    private val savedPoints = AtomicReference<List<FloatArray>>(emptyList())
    private val quad = floatBuffer(floatArrayOf(-1f,-1f, 1f,-1f, -1f,1f, 1f,1f))
    private val uv = floatBuffer(FloatArray(8))
    private val view = FloatArray(16)
    private val projection = FloatArray(16)
    private val vp = FloatArray(16)
    private val clip = FloatArray(4)
    private fun notify(message: String) { activity.runOnUiThread { onStatus(message) } }
    fun updatePoints(points: List<FloatArray>) { savedPoints.set(points.map { it.copyOf() }) }
    fun recordTap(x: Float, y: Float) { tap.set(x to y) }

    private fun shader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val success = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, success, 0)
        if (success[0] == 0) throw IllegalStateException(GLES20.glGetShaderInfoLog(shader))
        return shader
    }
    private fun link(vertex: String, fragment: String): Int {
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, vertex))
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, fragment))
        GLES20.glLinkProgram(program)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) throw IllegalStateException(GLES20.glGetProgramInfoLog(program))
        return program
    }
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val names = IntArray(1)
        GLES20.glGenTextures(1, names, 0)
        cameraTexture = names[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexture)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        cameraProgram = link(
            "attribute vec2 position; attribute vec2 uv; varying vec2 tex; void main(){gl_Position=vec4(position,0.0,1.0);tex=uv;}",
            "#extension GL_OES_EGL_image_external : require\nprecision mediump float; varying vec2 tex; uniform samplerExternalOES camera; void main(){gl_FragColor=texture2D(camera,tex);}"
        )
        cameraPosition = GLES20.glGetAttribLocation(cameraProgram, "position")
        cameraUv = GLES20.glGetAttribLocation(cameraProgram, "uv")
        cameraSampler = GLES20.glGetUniformLocation(cameraProgram, "camera")
        markerProgram = link(
            "attribute vec2 position; uniform float pointSize; void main(){gl_Position=vec4(position,0.0,1.0);gl_PointSize=pointSize;}",
            "precision mediump float; uniform vec4 color; void main(){gl_FragColor=color;}"
        )
        markerPosition = GLES20.glGetAttribLocation(markerProgram, "position")
        markerColor = GLES20.glGetUniformLocation(markerProgram, "color")
        markerSize = GLES20.glGetUniformLocation(markerProgram, "pointSize")
        uvValid = false
    }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenWidth = width.coerceAtLeast(1)
        screenHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, screenWidth, screenHeight)
        uvValid = false
    }
    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClearColor(0f,0f,0f,1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        val current = session ?: return
        if (cameraTexture == 0) return
        try {
            current.setCameraTextureName(cameraTexture)
            current.setDisplayGeometry(activity.windowManager.defaultDisplay.rotation, screenWidth, screenHeight)
            val frame = current.update()
            if (frame.hasDisplayGeometryChanged() || !uvValid) {
                quad.position(0); uv.position(0)
                frame.transformCoordinates2d(
                    Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, quad,
                    Coordinates2d.TEXTURE_NORMALIZED, uv
                )
                uv.position(0)
                uvValid = true
            }
            GLES20.glUseProgram(cameraProgram)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexture)
            GLES20.glUniform1i(cameraSampler, 0)
            GLES20.glEnableVertexAttribArray(cameraPosition)
            GLES20.glVertexAttribPointer(cameraPosition, 2, GLES20.GL_FLOAT, false, 0, quad.apply { position(0) })
            GLES20.glEnableVertexAttribArray(cameraUv)
            GLES20.glVertexAttribPointer(cameraUv, 2, GLES20.GL_FLOAT, false, 0, uv.apply { position(0) })
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(cameraPosition)
            GLES20.glDisableVertexAttribArray(cameraUv)

            val request = tap.getAndSet(null)
            if (request != null) {
                val hit = if (frame.camera.trackingState == TrackingState.TRACKING)
                    frame.hitTest(request.first, request.second).firstOrNull { result ->
                        val plane = result.trackable as? Plane
                        plane != null && plane.type == Plane.Type.HORIZONTAL_UPWARD_FACING &&
                            plane.trackingState == TrackingState.TRACKING && plane.isPoseInPolygon(result.hitPose)
                    } else null
                if (hit == null) notify("No tracked floor at that point. Move slowly and retry.")
                else {
                    val point = hit.hitPose.translation.copyOf()
                    activity.runOnUiThread { onCapture(point); onStatus("Corner captured") }
                }
            }
            if (frame.camera.trackingState == TrackingState.TRACKING) drawMarkers(frame.camera)
        } catch (e: Exception) { notify("AR: ${e.message ?: "waiting for tracking"}") }
    }
    private fun drawMarkers(camera: com.google.ar.core.Camera) {
        val points = savedPoints.get()
        if (points.isEmpty()) return
        camera.getViewMatrix(view, 0)
        camera.getProjectionMatrix(projection, 0, 0.1f, 100f)
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0)
        val projected = points.map { p ->
            Matrix.multiplyMV(clip, 0, vp, 0, floatArrayOf(p[0],p[1],p[2],1f), 0)
            if (clip[3] > 0.0001f) floatArrayOf(clip[0]/clip[3], clip[1]/clip[3]) else null
        }
        GLES20.glUseProgram(markerProgram)
        GLES20.glEnableVertexAttribArray(markerPosition)
        GLES20.glUniform1f(markerSize, 18f)
        GLES20.glUniform4f(markerColor, 1f,1f,1f,1f)
        // Draw each adjacent visible segment. Do not connect points hidden behind the camera.
        for (i in 1 until projected.size) {
            val a = projected[i-1] ?: continue
            val b = projected[i] ?: continue
            GLES20.glVertexAttribPointer(markerPosition,2,GLES20.GL_FLOAT,false,0,floatBuffer(a+b))
            GLES20.glLineWidth(4f)
            GLES20.glDrawArrays(GLES20.GL_LINES,0,2)
        }
        projected.forEachIndexed { index, p ->
            if (p == null) return@forEachIndexed
            if (index == 0) GLES20.glUniform4f(markerColor,1f,.8f,.15f,1f)
            else GLES20.glUniform4f(markerColor,1f,1f,1f,1f)
            GLES20.glVertexAttribPointer(markerPosition,2,GLES20.GL_FLOAT,false,0,floatBuffer(p))
            GLES20.glDrawArrays(GLES20.GL_POINTS,0,1)
        }
        GLES20.glDisableVertexAttribArray(markerPosition)
    }
    fun resume() {
        try {
            if (session == null) {
                session = Session(activity)
                session!!.configure(Config(session).apply { planeFindingMode = Config.PlaneFindingMode.HORIZONTAL })
            }
            session!!.resume()
            notify("Move slowly, then tap corners. White dots show captured points.")
        } catch (e: Exception) { notify("AR unavailable: ${e.message}") }
    }
    fun pause() { session?.pause() }
    fun close() { session?.close(); session = null }
}

@Composable
fun ArRoomScanner(onAdd: (List<Pt>) -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    var permitted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitted = it }
    var points by remember { mutableStateOf<List<FloatArray>>(emptyList()) }
    val currentPoints by rememberUpdatedState(points)
    var status by remember { mutableStateOf("Ready") }
    if (!permitted) {
        Button(onClick = { requestPermission.launch(Manifest.permission.CAMERA) }) { Text("ALLOW CAMERA") }
        return
    }
    if (activity == null) { Text("Activity unavailable"); return }
    val renderer = remember(activity) { FloorArRenderer(activity, { p -> points = currentPoints + p }, { status = it }) }
    SideEffect { renderer.updatePoints(points) }
    var surface by remember { mutableStateOf<GLSurfaceView?>(null) }
    val lifecycle = activity as LifecycleOwner
    DisposableEffect(renderer, surface, lifecycle) {
        val view = surface
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { view?.onResume(); view?.queueEvent { renderer.resume() } }
                Lifecycle.Event.ON_PAUSE -> { view?.queueEvent { renderer.pause() }; view?.onPause() }
                else -> Unit
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        if (view != null && lifecycle.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            view.onResume()
            view.queueEvent { renderer.resume() }
        }
        onDispose {
            lifecycle.lifecycle.removeObserver(observer)
            view?.queueEvent { renderer.pause(); renderer.close() }
            view?.onPause()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AR FLOOR SCAN", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text("Tap as many corners as needed, in order. Yellow = first point, white = others.", color = Color.White)
        AndroidView(
            factory = { ctx -> GLSurfaceView(ctx).apply {
                setEGLContextClientVersion(2)
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_UP) renderer.recordTap(event.x,event.y)
                    true
                }
                surface = this
            } },
            modifier = Modifier.fillMaxWidth().height(360.dp)
        )
        Text("Corners captured: ${points.size}", color = Color.White)
        Text(status, color = Color.White)
        points.forEachIndexed { index, p ->
            Text("${index+1}. X ${"%.2f".format(p[0]*3.28084)} ft | Z ${"%.2f".format(p[2]*3.28084)} ft", color = Color.White)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { points = points.dropLast(1) }, enabled = points.isNotEmpty()) { Text("UNDO") }
            OutlinedButton(onClick = { points = emptyList() }) { Text("CLEAR") }
        }
        Button(onClick = {
            val first = points.first()
            val polygon = points.map { Pt((it[0]-first[0])*3.28084, (it[2]-first[2])*3.28084) }
            if (RoomGeometry.validPolygon(polygon)) onAdd(polygon)
            else status = "Outline invalid. Capture corners around the perimeter in order."
        }, enabled = points.size >= 3, modifier = Modifier.fillMaxWidth()) { Text("REVIEW FLOOR OUTLINE") }
        Text("AR measurements are estimates. Verify dimensions with a tape or laser.", color = Color.White)
    }
}
