package com.team1032.sehat5.sensing.pose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.team1032.sehat5.TAG
import com.team1032.sehat5.ui.theme.Sehat
import java.util.concurrent.Executors
import kotlin.math.min

private const val MODEL = "models/pose_landmarker_lite.task"
// Cap at ~15 FPS (TECH_STACK §2). Not 66 ms: camera frames arrive every ~33 ms with jitter, and a 65 ms frame
// rejected by a 66 ms gate waits for the next one at ~99 ms, which measured 11.9 FPS on the OnePlus 7T.
private const val MIN_FRAME_MS = 50L
private val SIDES = listOf(intArrayOf(23, 25, 27), intArrayOf(24, 26, 28))  // hip, knee, ankle: left, right

/** True when hip, knee and ankle on either side are visible enough to measure (the green frame). */
fun bodyVisible(lm: List<Landmark>, minVis: Float = 0.5f): Boolean =
    lm.size >= 33 && SIDES.any { s -> s.all { lm[it].visibility >= minVis } }

/**
 * Camera preview with the pose drawn on top. Every analysed frame (upright, y down, timestamped with
 * [SystemClock.elapsedRealtime]) goes to [onFrame] on the camera thread, with the inference time in ms.
 * Frames are never stored: only the 33 landmarks leave this function (CLAUDE.md rule 2).
 */
@Composable
fun PoseCamera(front: Boolean, modifier: Modifier, onFrame: (PoseFrame, Long) -> Unit, onError: (String) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var latest by remember { mutableStateOf<List<Landmark>>(emptyList()) }
    val previewView = remember { PreviewView(ctx).apply {
        scaleType = PreviewView.ScaleType.FIT_CENTER
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE  // a TextureView clips; a SurfaceView can draw over STOP
    } }

    DisposableEffect(front) {
        val exec = Executors.newSingleThreadExecutor()
        val main = ContextCompat.getMainExecutor(ctx)
        var landmarker: PoseLandmarker? = null
        var modelFailed = false
        var badFrames = 0
        var lastMs = 0L
        val ratio = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
        val preview = Preview.Builder().setResolutionSelector(ratio).build().also { it.surfaceProvider = previewView.surfaceProvider }
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                    .build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        analysis.setAnalyzer(exec) { img ->
            img.use {
                val t = SystemClock.elapsedRealtime()
                if (t - lastMs < MIN_FRAME_MS) return@setAnalyzer
                lastMs = t
                if (modelFailed) return@setAnalyzer
                val lm = landmarker ?: createLandmarker(ctx).also { landmarker = it } ?: run {
                    modelFailed = true; main.execute { onError("model") }; return@setAnalyzer
                }
                val bmp = upright(it)
                val t0 = SystemClock.elapsedRealtime()
                val res = try { lm.detectForVideo(BitmapImageBuilder(bmp).build(), t).also { badFrames = 0 } } catch (e: Exception) {
                    // Uncaught here it would close the app mid-check. Skip a bad frame; after a few, offer the tap counter.
                    Log.w(TAG, "pose: frame failed", e)
                    if (++badFrames >= 5) { modelFailed = true; main.execute { onError("model") } }
                    return@setAnalyzer
                }
                val inferMs = SystemClock.elapsedRealtime() - t0
                val pts = res.landmarks().firstOrNull()?.map { p ->
                    Landmark(p.x(), p.y(), p.visibility().orElse(0f))
                } ?: emptyList()
                onFrame(PoseFrame(t, pts, bmp.width, bmp.height), inferMs)
                main.execute { latest = pts }
            }
        }
        val providerFuture = ProcessCameraProvider.getInstance(ctx)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                provider.unbindAll()
                val sel = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                provider.bindToLifecycle(owner, sel, preview, analysis)
            } catch (e: Exception) {
                Log.e(TAG, "pose: camera bind failed", e)
                onError("camera")
            }
        }, main)

        onDispose {
            // Order matters: stop frames first, then close the model on its own thread after any frame in flight.
            runCatching { providerFuture.get().unbind(preview, analysis) }
            analysis.clearAnalyzer()
            exec.execute { landmarker?.close(); landmarker = null }
            exec.shutdown()
        }
    }

    val tracked = bodyVisible(latest)
    Box(modifier.clip(com.team1032.sehat5.ui.components.Card).border(6.dp, if (tracked) Sehat.colors.ok else Sehat.colors.outline, com.team1032.sehat5.ui.components.Card)) {
        AndroidView({ previewView }, Modifier.fillMaxSize())
        val joint = Sehat.colors.note
        Canvas(Modifier.fillMaxSize()) {
            if (latest.size < 33) return@Canvas
            // FIT_CENTER on a 3:4 upright stream: map normalised landmarks into the letterboxed picture.
            val s = min(size.width / 3f, size.height / 4f)
            val w = 3f * s; val h = 4f * s
            val ox = (size.width - w) / 2; val oy = (size.height - h) / 2
            fun pt(i: Int) = latest[i].let { Offset(ox + (if (front) 1 - it.x else it.x) * w, oy + it.y * h) }
            SIDES.forEach { side ->
                if (side.all { latest[it].visibility >= 0.5f }) {
                    drawLine(Color.Yellow, pt(side[0]), pt(side[1]), 8f)
                    drawLine(Color.Yellow, pt(side[1]), pt(side[2]), 8f)
                    side.forEach { drawCircle(joint, 14f, pt(it)) }
                }
            }
        }
    }
}

/** GPU first, CPU if the GPU delegate fails (TECH_STACK §2). Runs on the camera thread, which then owns it. */
private fun createLandmarker(ctx: Context): PoseLandmarker? {
    for (d in listOf(Delegate.GPU, Delegate.CPU)) {
        try {
            val opts = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).setDelegate(d).build())
                .setRunningMode(RunningMode.VIDEO)
                .setNumPoses(1)
                .build()
            return PoseLandmarker.createFromOptions(ctx, opts).also { Log.i(TAG, "pose: landmarker on $d") }
        } catch (e: Exception) {
            Log.w(TAG, "pose: $d delegate failed: ${e.message}")
        }
    }
    return null
}

/** Sensor-oriented RGBA frame to an upright bitmap (y down), as the detector expects. */
private fun upright(img: ImageProxy): Bitmap {
    val bmp = img.toBitmap()
    val deg = img.imageInfo.rotationDegrees
    if (deg == 0) return bmp
    val m = Matrix().apply { postRotate(deg.toFloat()) }
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
}
