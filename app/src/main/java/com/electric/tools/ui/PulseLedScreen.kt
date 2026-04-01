package com.electric.tools.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors

// ── Colors ────────────────────────────────────────────────────────────────────
private val LBg      = Color(0xFF121212)
private val LSurface = Color(0xFF1E1E1E)
private val LField   = Color(0xFF2A2A2A)
private val LBorder  = Color(0xFF3A3A3A)
private val LText    = Color(0xFFEEEEEE)
private val LSub     = Color(0xFF9E9E9E)
private val LBlue    = Color(0xFF4FC3F7)
private val LRed     = Color(0xFFEF5350)
private val LRedDim  = Color(0xFF4A1010)
private val LGreen   = Color(0xFF00C853)

// ── Blink detection thresholds ────────────────────────────────────────────────
private const val RED_THRESHOLD   = 180   // min red channel value
private const val RATIO_THRESHOLD = 1.6f  // red must be 1.6× green & blue
private const val DEBOUNCE_MS     = 300L  // ignore pulses within 300ms

// ── LED Analyzer ──────────────────────────────────────────────────────────────
class LedBlinkAnalyzer(
    private val onBlink: () -> Unit
) : ImageAnalysis.Analyzer {

    private var lastBlinkTime = 0L

    override fun analyze(image: ImageProxy) {
        try {
            val plane  = image.planes[0]
            val buffer = plane.buffer
            val bytes  = ByteArray(buffer.remaining()).also { buffer.get(it) }

            val w = image.width
            val h = image.height
            // Sample center 20×20 region
            val cx = w / 2; val cy = h / 2; val half = 10
            var rSum = 0L; var gSum = 0L; var bSum = 0L; var count = 0

            // ImageAnalysis default format is YUV_420_888
            // Plane[0] = Y (luma), we need RGB — use pixel stride to sample
            val pixelStride = plane.pixelStride
            val rowStride   = plane.rowStride

            // Re-read from original buffer for center crop
            image.planes[0].buffer.rewind()
            val yPlane = image.planes[0].buffer
            val uPlane = image.planes[1].buffer
            val vPlane = image.planes[2].buffer
            val uvPixelStride = image.planes[1].pixelStride
            val uvRowStride   = image.planes[1].rowStride

            for (dy in -half until half) {
                for (dx in -half until half) {
                    val px = cx + dx; val py = cy + dy
                    if (px < 0 || py < 0 || px >= w || py >= h) continue

                    val yIdx = py * image.planes[0].rowStride + px * image.planes[0].pixelStride
                    val uvIdx = (py / 2) * uvRowStride + (px / 2) * uvPixelStride

                    if (yIdx >= yPlane.limit() || uvIdx >= uPlane.limit()) continue

                    val Y  = (yPlane.get(yIdx).toInt() and 0xFF)
                    val U  = (uPlane.get(uvIdx).toInt() and 0xFF) - 128
                    val V  = (vPlane.get(uvIdx).toInt() and 0xFF) - 128

                    val r = (Y + 1.402f * V).toInt().coerceIn(0, 255)
                    val g = (Y - 0.344f * U - 0.714f * V).toInt().coerceIn(0, 255)
                    val b = (Y + 1.772f * U).toInt().coerceIn(0, 255)

                    rSum += r; gSum += g; bSum += b; count++
                }
            }

            if (count == 0) return
            val avgR = rSum / count
            val avgG = (gSum / count).coerceAtLeast(1)
            val avgB = (bSum / count).coerceAtLeast(1)

            val isRed = avgR > RED_THRESHOLD &&
                        avgR.toFloat() / avgG > RATIO_THRESHOLD &&
                        avgR.toFloat() / avgB > RATIO_THRESHOLD

            if (isRed) {
                val now = System.currentTimeMillis()
                if (now - lastBlinkTime > DEBOUNCE_MS) {
                    lastBlinkTime = now
                    onBlink()
                }
            }
        } catch (e: Exception) {
            Log.e("LedAnalyzer", "analyze error", e)
        } finally {
            image.close()
        }
    }
}

// ── Main Screen ───────────────────────────────────────────────────────────────
@Composable
fun PulseLedScreen(onBack: () -> Unit = {}) {
    val context       = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // State
    var impKwh      by rememberSaveable { mutableStateOf("1600") }
    var loadWatts   by rememberSaveable { mutableStateOf(0.0) }
    var isRunning   by remember { mutableStateOf(false) }
    var blinkFlash  by remember { mutableStateOf(false) }
    var hasCamPerm  by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
        )
    }

    // Pulse timing
    var lastPulseTime by remember { mutableStateOf(0L) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCamPerm = granted }

    // CameraX objects
    val cameraExecutor  = remember { Executors.newSingleThreadExecutor() }
    val previewView     = remember { PreviewView(context) }
    var cameraProvider  by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    // Blink callback — runs on camera thread, post to main
    val onBlink: () -> Unit = {
        val now = System.currentTimeMillis()
        val prev = lastPulseTime
        lastPulseTime = now
        if (prev > 0) {
            val tSec = (now - prev) / 1000.0
            val imp  = impKwh.toDoubleOrNull()?.takeIf { it > 0 } ?: 1600.0
            loadWatts = (3_600_000.0) / (imp * tSec)
        }
        blinkFlash = true
    }

    // Bind / unbind camera when isRunning changes
    LaunchedEffect(isRunning) {
        if (!hasCamPerm) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            val provider = providerFuture.get()
            cameraProvider = provider
            provider.unbindAll()
            if (!isRunning) return@addListener

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(cameraExecutor, LedBlinkAnalyzer(onBlink)) }

            try {
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            } catch (e: Exception) {
                Log.e("PulseLed", "Camera bind failed", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    // Reset flash after short delay
    LaunchedEffect(blinkFlash) {
        if (blinkFlash) {
            kotlinx.coroutines.delay(150)
            blinkFlash = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraProvider?.unbindAll()
            cameraExecutor.shutdown()
        }
    }

    // Blink indicator color animation
    val blinkColor by animateColorAsState(
        targetValue = if (blinkFlash) LRed else LRedDim,
        animationSpec = tween(100),
        label = "blink"
    )

    // ── UI ────────────────────────────────────────────────────────────────────
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LBg)
            .padding(16.dp)
    ) {
        // Header
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LSub)
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Filled.Bolt, null, tint = LBlue, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Read LED Directly",
                fontSize = 18.sp, fontWeight = FontWeight.Bold, color = LText,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(24.dp))

        // Camera + Blink indicator circles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Camera circle
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .clip(CircleShape)
                        .border(2.dp, LBlue, CircleShape)
                        .background(Color.Black)
                ) {
                    if (hasCamPerm && isRunning) {
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (!hasCamPerm) "No\nPermission" else "Camera\nOff",
                                color = LSub, fontSize = 13.sp, textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Camera", fontSize = 11.sp, color = LSub)
            }

            // Blink indicator circle
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .shadow(if (blinkFlash) 24.dp else 4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(blinkColor)
                        .border(2.dp, LRed.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (blinkFlash) "●" else "○",
                        fontSize = 48.sp,
                        color = if (blinkFlash) Color.White else LRed.copy(alpha = 0.4f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("Blink Detector", fontSize = 11.sp, color = LSub)
            }
        }

        Spacer(Modifier.height(28.dp))

        // Imp/kWh input
        Text("Meter Constant", fontSize = 11.sp, color = LSub, letterSpacing = 0.4.sp)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = impKwh,
            onValueChange = { impKwh = it },
            label = { Text("Imp / kWh", fontSize = 12.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            textStyle = TextStyle(fontSize = 15.sp, color = LText),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LBlue,
                unfocusedBorderColor = LBorder,
                focusedLabelColor = LBlue,
                unfocusedLabelColor = LSub,
                focusedTextColor = LText,
                unfocusedTextColor = LText,
                cursorColor = LBlue,
                focusedContainerColor = LField,
                unfocusedContainerColor = LField
            )
        )

        Spacer(Modifier.height(24.dp))

        // START / STOP button
        Button(
            onClick = {
                if (!hasCamPerm) {
                    permLauncher.launch(Manifest.permission.CAMERA)
                } else {
                    isRunning = !isRunning
                    if (!isRunning) lastPulseTime = 0L
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRunning) LRed else LGreen
            )
        ) {
            Text(
                text = when {
                    !hasCamPerm -> "Grant Camera Permission"
                    isRunning   -> "⏹  STOP"
                    else        -> "▶  START"
                },
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Spacer(Modifier.height(36.dp))

        // Load display
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Instant Load", fontSize = 13.sp, color = LSub, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
                Text(
                    text = if (loadWatts > 0) "%.0f".format(loadWatts) else "—",
                    fontSize = 72.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (loadWatts > 0) LGreen else LSub,
                    textAlign = TextAlign.Center
                )
                if (loadWatts > 0) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "W",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = LGreen,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
            }
            if (loadWatts > 0) {
                Text(
                    "= %.3f kW".format(loadWatts / 1000.0),
                    fontSize = 14.sp,
                    color = LSub
                )
            }
        }
    }
}
