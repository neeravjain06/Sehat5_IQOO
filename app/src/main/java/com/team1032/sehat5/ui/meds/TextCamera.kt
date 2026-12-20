package com.team1032.sehat5.ui.meds

import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.team1032.sehat5.TAG
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Back camera + offline text recognition, about two frames a second. Each frame is read in memory
 * and dropped; nothing is written to disk (rule 2). [onText] gets the lines of the latest frame.
 */
@androidx.annotation.OptIn(markerClass = [androidx.camera.core.ExperimentalGetImage::class])
@Composable
fun TextCamera(onText: (List<String>) -> Unit, modifier: Modifier = Modifier.fillMaxWidth().height(320.dp)) {
    val ctx = LocalContext.current
    val deliver by rememberUpdatedState(onText)  // the camera outlives a recomposition; always call the newest one
    val owner = LocalLifecycleOwner.current
    val view = remember { PreviewView(ctx).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }  // TextureView: clips and scrolls with the page
    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    val worker = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(ctx)
        var provider: ProcessCameraProvider? = null
        val closed = AtomicBoolean(false)
        future.addListener({
            if (closed.get()) return@addListener  // left the screen before the camera was ready
            runCatching {
                provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                var last = 0L
                val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                analysis.setAnalyzer(worker) { proxy ->
                    val now = System.currentTimeMillis()
                    val media = proxy.image
                    if (media == null || closed.get() || now - last < 500) { proxy.close(); return@setAnalyzer }
                    last = now
                    // process() throws if the screen closed between the check above and here.
                    runCatching { recognizer.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)) }
                        .onFailure { proxy.close() }.getOrNull()
                        ?.addOnSuccessListener { r -> if (!closed.get()) deliver(r.textBlocks.flatMap { b -> b.lines.map { it.text } }) }
                        ?.addOnCompleteListener { proxy.close() }
                }
                provider?.unbindAll()
                provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }.onFailure { Log.e(TAG, "meds: camera bind failed", it) }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose { closed.set(true); provider?.unbindAll(); recognizer.close(); worker.shutdown() }
    }
    AndroidView({ view }, modifier.clip(com.team1032.sehat5.ui.components.Card))
}
