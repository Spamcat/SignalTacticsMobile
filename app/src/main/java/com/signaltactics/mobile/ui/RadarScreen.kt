package com.signaltactics.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.signaltactics.mobile.data.DeviceUi
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Radar scale: rings at 0 / 2 / 5 / 10 m; blips beyond 10 m clamp to the edge. */
const val RADAR_MAX_M = 10.0
val RADAR_RINGS_M: List<Double> = listOf(0.0, 2.0, 5.0, 10.0)

/** BLE carries no bearing, so angle is a stable hash of the address (upstream `getAngle()`). */
fun radarAngleDegrees(address: String): Double =
    ((address.hashCode() % 360) + 360) % 360.0

fun radarRadiusFraction(distanceM: Double?): Float =
    ((distanceM ?: RADAR_MAX_M) / RADAR_MAX_M).coerceIn(0.0, 1.0).toFloat()

@Composable
fun RadarScreen(devices: List<DeviceUi>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(8.dp),
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = min(size.width, size.height) / 2f - 8f
            val ringColor = Color(0xFFBDBDBD)
            RADAR_RINGS_M.forEach { distance ->
                val radius = maxRadius * radarRadiusFraction(distance)
                drawCircle(
                    color = ringColor,
                    radius = radius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            drawCircle(color = ringColor, radius = 2.dp.toPx(), center = center)
            devices.forEach { device ->
                val angle = Math.toRadians(radarAngleDegrees(device.address))
                val radius = maxRadius * radarRadiusFraction(device.smoothedDistanceM())
                drawCircle(
                    color = stateColorFor(device.state, device.stateKind),
                    radius = 4.dp.toPx(),
                    center = Offset(
                        center.x + radius * cos(angle).toFloat(),
                        center.y + radius * sin(angle).toFloat(),
                    ),
                )
            }
        }
        Text(
            text = "Rings: 0 / 2 / 5 / 10 m. Angle from address hash (BLE has no bearing); radius from smoothed distance. ${devices.size} device(s).",
            modifier = Modifier.padding(16.dp),
        )
    }
}
