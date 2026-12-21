package com.example.shutup.ui.capture

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shutup.R
import com.example.shutup.domain.mapping.PdrPolygonBuilder
import com.example.shutup.ui.components.PrimaryOrangeButton
import com.example.shutup.ui.components.SecondaryWhiteButton
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.components.WarmGradientCanvas
import com.example.shutup.ui.theme.BrandAmberDeep
import com.example.shutup.ui.theme.BrandAmberSoft
import com.example.shutup.ui.theme.BrandOrange
import com.example.shutup.ui.theme.BrandTeal
import com.example.shutup.ui.theme.BrandTealDeep
import com.example.shutup.ui.theme.BrandTealSoft
import com.example.shutup.ui.theme.CardBorder
import com.example.shutup.ui.theme.InkPrimary
import com.example.shutup.ui.theme.PureWhite
import com.example.shutup.ui.theme.SoftSurface
import java.util.Locale

/**
 * Optional Walk-to-Map PDR screen: walk along a room's edges to sketch a 2D outline
 * using step detector + compass rotation vector (zero camera/AR battery drain).
 */
@Composable
fun WalkToMapScreen(
    onBack: () -> Unit,
    onContinueToWifiScan: () -> Unit
) {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val stepSensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) }
    val rotationSensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }

    val builder = remember { PdrPolygonBuilder(stepLengthMeters = 0.68f) }
    var isRecording by remember { mutableStateOf(false) }
    var headingDeg by remember { mutableFloatStateOf(0f) }
    var summary by remember { mutableStateOf(builder.buildSummary()) }

    DisposableEffect(isRecording) {
        if (!isRecording || sensorManager == null) {
            return@DisposableEffect onDispose {}
        }
        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        SensorManager.getOrientation(rotMatrix, orientation)
                        val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                        headingDeg = deg
                    }
                    Sensor.TYPE_STEP_DETECTOR -> {
                        builder.recordStep(headingDeg)
                        summary = builder.buildSummary()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        stepSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
        rotationSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }

        onDispose {
            sensorManager.unregisterListener(listener)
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
                        .background(PureWhite)
                        .border(1.dp, CardBorder, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = "Back",
                        tint = InkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Walk-to-Map", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Walk the room perimeter to sketch its outline",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                    )
                }
                StatusPill(
                    text = if (isRecording) "Recording" else "PDR",
                    containerColor = if (isRecording) BrandTealSoft else BrandAmberSoft,
                    contentColor = if (isRecording) BrandTealDeep else BrandAmberDeep
                )
            }

            if (stepSensor == null || rotationSensor == null) {
                ShutUpCard(contentPadding = PaddingValues(18.dp)) {
                    Text("Motion Sensors Unavailable", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "This device lacks a step detector or rotation vector sensor. You can still mark rooms accurately with a 5-second Wi-Fi scan!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            ShutUpCard(contentPadding = PaddingValues(16.dp), modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SoftSurface)
                        .padding(16.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val pts = summary.normalizedPoints
                        if (pts.isEmpty()) return@Canvas
                        val pad = 28f
                        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                        val usableH = (size.height - pad * 2).coerceAtLeast(1f)
                        fun map(p: com.example.shutup.domain.mapping.Point2D) =
                            Offset(pad + p.x * usableW, pad + p.y * usableH)

                        if (pts.size >= 2) {
                            val path = Path().apply {
                                val first = map(pts.first())
                                moveTo(first.x, first.y)
                                for (i in 1 until pts.size) {
                                    val next = map(pts[i])
                                    lineTo(next.x, next.y)
                                }
                            }
                            drawPath(
                                path = path,
                                color = BrandOrange,
                                style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        val current = map(pts.last())
                        drawCircle(color = BrandTeal.copy(alpha = 0.25f), radius = 22f, center = current)
                        drawCircle(color = BrandTeal, radius = 10f, center = current)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatColumn("Steps", "${summary.stepCount}")
                    StatColumn("Heading", "${headingDeg.toInt()}°")
                    StatColumn("Perimeter", String.format(Locale.US, "%.1f m", summary.perimeterMeters))
                    StatColumn("Est. Area", String.format(Locale.US, "%.0f m²", summary.estimatedAreaSqMeters))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryWhiteButton(
                    text = "Reset",
                    onClick = {
                        builder.reset()
                        summary = builder.buildSummary()
                    },
                    modifier = Modifier.weight(1f)
                )
                PrimaryOrangeButton(
                    text = if (isRecording) "Pause Walk" else "Start Walking",
                    onClick = { isRecording = !isRecording },
                    modifier = Modifier.weight(1.4f)
                )
            }

            Box(modifier = Modifier.padding(bottom = 12.dp)) {
                SecondaryWhiteButton(
                    text = "Next: Capture Wi-Fi Fingerprint",
                    onClick = {
                        isRecording = false
                        onContinueToWifiScan()
                    }
                )
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
