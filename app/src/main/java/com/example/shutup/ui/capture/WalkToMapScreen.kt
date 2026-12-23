package com.example.shutup.ui.capture

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.domain.classifier.RoomClassifier
import com.example.shutup.engine.indoor.CapturedFingerprintResult
import com.example.shutup.engine.indoor.IndoorRoomMonitor
import com.example.shutup.ui.components.PrimaryOrangeButton
import com.example.shutup.ui.components.SecondaryWhiteButton
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.components.WarmGradientCanvas
import com.example.shutup.ui.theme.BrandOrange
import com.example.shutup.ui.theme.BrandOrangeSoft
import com.example.shutup.ui.theme.BrandTeal
import com.example.shutup.ui.theme.BrandTealDeep
import com.example.shutup.ui.theme.BrandTealSoft
import com.example.shutup.ui.theme.PureWhite
import kotlinx.coroutines.launch

private data class CornerCapture(
    val index: Int,
    val fingerprint: CapturedFingerprintResult,
    val headingDeg: Float
)

/**
 * Animated guided corner-marking screen:
 * Walks the user corner-by-corner around a room, captures a real Wi-Fi scan at each corner,
 * and merges all corner scans to sharpen room boundaries (even for adjacent rooms 5–10 steps apart).
 */
@Composable
fun WalkToMapScreen(
    indoorRoomMonitor: IndoorRoomMonitor,
    onBack: () -> Unit,
    onFinishWithCorners: (fingerprint: CapturedFingerprintResult, cornerCount: Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val rotationSensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }

    var headingDeg by remember { mutableFloatStateOf(0f) }
    var isScanning by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val corners = remember { mutableStateListOf<CornerCapture>() }

    val targetCornerIndex = corners.size // 0-based next corner
    val totalGuideCorners = 4

    DisposableEffect(rotationSensor) {
        if (sensorManager == null || rotationSensor == null) {
            return@DisposableEffect onDispose {}
        }
        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                    SensorManager.getOrientation(rotMatrix, orientation)
                    headingDeg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "cornerAnim")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val walkProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "walkDot"
    )

    fun markCurrentCorner() {
        if (isScanning) return
        isScanning = true
        errorText = null
        scope.launch {
            val fp = indoorRoomMonitor.captureRoomFingerprint(sampleCount = 2, intervalMillis = 900L)
            isScanning = false
            if (fp.meanRssiByBssid.isEmpty()) {
                errorText = "No Wi-Fi signal found here. Make sure Wi-Fi and Location are ON."
            } else {
                corners.add(
                    CornerCapture(
                        index = corners.size + 1,
                        fingerprint = fp,
                        headingDeg = headingDeg
                    )
                )
            }
        }
    }

    WarmGradientCanvas {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Mark Room Corners",
                        style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onBackground)
                    )
                    Text(
                        "Improves accuracy for nearby rooms",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                StatusPill(
                    text = "${corners.size}/$totalGuideCorners",
                    containerColor = if (corners.size >= 3) BrandTealSoft else BrandOrangeSoft,
                    contentColor = if (corners.size >= 3) BrandTealDeep else BrandOrange
                )
            }

            // Animated step instruction card
            ShutUpCard(contentPadding = PaddingValues(16.dp)) {
                val stepTitle = when {
                    corners.isEmpty() -> "Walk to Corner 1"
                    corners.size < totalGuideCorners -> "Walk along the wall to Corner ${corners.size + 1}"
                    else -> "All 4 corners marked!"
                }
                val stepDesc = when {
                    corners.isEmpty() -> "Stand in any corner of the room, then tap Mark Corner."
                    corners.size < 3 -> "Tap Mark Corner at each corner. Mark at least 3 corners to finish."
                    corners.size < totalGuideCorners -> "One more corner for best accuracy, or tap Done now."
                    else -> "Tap Done to combine all corner scans with your room center."
                }
                Text(
                    text = stepTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stepDesc,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                )
                if (errorText != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD93025), fontSize = 12.sp)
                    )
                }
            }

            // Animated Room Diagram Canvas
            ShutUpCard(
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                val surfaceVar = MaterialTheme.colorScheme.surfaceVariant
                val outlineCol = MaterialTheme.colorScheme.outline
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(surfaceVar)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val padX = size.width * 0.16f
                        val padY = size.height * 0.18f
                        val pts = listOf(
                            Offset(padX, padY),                              // Corner 1: Top-left
                            Offset(size.width - padX, padY),                 // Corner 2: Top-right
                            Offset(size.width - padX, size.height - padY),   // Corner 3: Bottom-right
                            Offset(padX, size.height - padY)                 // Corner 4: Bottom-left
                        )

                        // Soft filled interior once 3+ corners marked
                        if (corners.size >= 3) {
                            val fillPath = Path().apply {
                                val count = corners.size.coerceAtMost(4)
                                moveTo(pts[0].x, pts[0].y)
                                for (i in 1 until count) lineTo(pts[i].x, pts[i].y)
                                close()
                            }
                            drawPath(path = fillPath, color = BrandTeal.copy(alpha = 0.14f))
                        }

                        // Dashed room outline guide
                        val guidePath = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            lineTo(pts[1].x, pts[1].y)
                            lineTo(pts[2].x, pts[2].y)
                            lineTo(pts[3].x, pts[3].y)
                            close()
                        }
                        drawPath(
                            path = guidePath,
                            color = outlineCol,
                            style = Stroke(
                                width = 6f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f))
                            )
                        )

                        // Solid teal edges for already-completed walls
                        val markedCount = corners.size.coerceAtMost(4)
                        if (markedCount >= 2) {
                            val donePath = Path().apply {
                                moveTo(pts[0].x, pts[0].y)
                                for (i in 1 until markedCount) lineTo(pts[i].x, pts[i].y)
                                if (markedCount == 4) close()
                            }
                            drawPath(
                                path = donePath,
                                color = BrandTeal,
                                style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        // Animated walking dot from previous corner -> next target corner
                        if (targetCornerIndex in 1 until 4) {
                            val from = pts[targetCornerIndex - 1]
                            val to = pts[targetCornerIndex]
                            val wx = from.x + (to.x - from.x) * walkProgress
                            val wy = from.y + (to.y - from.y) * walkProgress
                            drawCircle(color = BrandOrange.copy(alpha = 0.25f), radius = 22f, center = Offset(wx, wy))
                            drawCircle(color = BrandOrange, radius = 9f, center = Offset(wx, wy))
                        }

                        // Draw corner nodes
                        pts.forEachIndexed { idx, p ->
                            val isDone = idx < markedCount
                            val isNext = idx == targetCornerIndex && targetCornerIndex < 4
                            when {
                                isDone -> {
                                    drawCircle(color = BrandTeal, radius = 22f, center = p)
                                    drawCircle(color = PureWhite, radius = 8f, center = p)
                                }
                                isNext -> {
                                    drawCircle(
                                        color = BrandOrange.copy(alpha = 0.26f),
                                        radius = 30f * pulse,
                                        center = p
                                    )
                                    drawCircle(color = BrandOrange, radius = 20f, center = p)
                                    drawCircle(color = PureWhite, radius = 7f, center = p)
                                }
                                else -> {
                                    drawCircle(color = outlineCol, radius = 14f, center = p)
                                    drawCircle(color = surfaceVar, radius = 7f, center = p)
                                }
                            }
                        }

                        // Subtle center marker
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawCircle(color = BrandTeal.copy(alpha = 0.16f), radius = 16f, center = Offset(cx, cy))
                        drawCircle(color = BrandTeal.copy(alpha = 0.55f), radius = 5f, center = Offset(cx, cy))
                    }

                    if (isScanning) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = BrandOrange,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "Scanning Corner ${corners.size + 1}…",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    CornerStat("Marked", "${corners.size}")
                    CornerStat(
                        "Last APs",
                        corners.lastOrNull()?.fingerprint?.meanRssiByBssid?.size?.toString() ?: "—"
                    )
                    CornerStat("Heading", if (rotationSensor != null) "${headingDeg.toInt()}°" else "—")
                }
            }

            // Actions
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryWhiteButton(
                    text = if (corners.isEmpty()) "Reset" else "Undo",
                    onClick = {
                        if (!isScanning && corners.isNotEmpty()) {
                            corners.removeAt(corners.lastIndex)
                        }
                    },
                    modifier = Modifier.weight(0.9f)
                )
                PrimaryOrangeButton(
                    text = when {
                        isScanning -> "Scanning…"
                        corners.size >= 4 -> "Add Extra Corner"
                        else -> "Mark Corner ${corners.size + 1}"
                    },
                    enabled = !isScanning && corners.size < 8,
                    onClick = { markCurrentCorner() },
                    modifier = Modifier.weight(1.5f)
                )
            }

            Box(modifier = Modifier.padding(bottom = 12.dp)) {
                PrimaryOrangeButton(
                    text = if (corners.size >= 3) "Done (${corners.size} Corners)" else "Mark at least 3 corners",
                    enabled = !isScanning && corners.size >= 3,
                    onClick = {
                        val merged = mergeCornerFingerprints(corners.map { it.fingerprint })
                        onFinishWithCorners(merged, corners.size)
                    }
                )
            }
        }
    }
}

private fun mergeCornerFingerprints(list: List<CapturedFingerprintResult>): CapturedFingerprintResult {
    val buckets = mutableMapOf<String, MutableList<Float>>()
    val pressures = mutableListOf<Float>()
    var totalSamples = 0
    for (fp in list) {
        totalSamples += fp.sampleCount
        fp.pressureHpa?.takeIf { it.isFinite() }?.let(pressures::add)
        for ((bssid, rssi) in fp.meanRssiByBssid) {
            if (rssi.isFinite()) {
                buckets.getOrPut(bssid.lowercase()) { mutableListOf() }.add(rssi)
            }
        }
    }
    val meanMap = buckets.mapValues { (_, vals) -> vals.average().toFloat() }
    val avgPressure = if (pressures.isNotEmpty()) pressures.average().toFloat() else null
    return CapturedFingerprintResult(
        meanRssiByBssid = meanMap,
        pressureHpa = avgPressure,
        sampleCount = totalSamples.coerceAtLeast(1)
    )
}

@Composable
private fun CornerStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
        )
    }
}
