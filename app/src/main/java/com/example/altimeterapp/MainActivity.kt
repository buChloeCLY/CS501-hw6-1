package com.example.altimeterapp

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.altimeterapp.ui.theme.AltimeterAppTheme
import kotlin.math.pow

class MainActivity : ComponentActivity(), SensorEventListener {

    // Sensor manager and pressure sensor
    private lateinit var sensorManager: SensorManager
    private var pressureSensor: Sensor? = null

    // UI state variables
    private val pressureState = mutableStateOf(1013.25f)
    private val altitudeState = mutableStateOf(0.0)
    private val isSimulating = mutableStateOf(false)

    private val P0 = 1013.25 // Standard pressure at sea level

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        pressureSensor = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

        setContent {
            AltimeterAppTheme {
                AltimeterScreen(
                    pressure = pressureState.value,
                    altitude = altitudeState.value,
                    sensorAvailable = pressureSensor != null,
                    isSimulating = isSimulating.value,
                    onSimulateToggle = { isSimulating.value = it },
                    // When slider changes simulated pressure
                    onSimPressureChange = { newPressure ->
                        pressureState.value = newPressure
                        altitudeState.value = pressureToAltitude(newPressure)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Register sensor only if available
        pressureSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    // When actual sensor pressure changes
    override fun onSensorChanged(event: SensorEvent?) {
        if (!isSimulating.value && event?.sensor?.type == Sensor.TYPE_PRESSURE) {
            val pressure = event.values[0]
            pressureState.value = pressure
            altitudeState.value = pressureToAltitude(pressure)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // Convert pressure (hPa) to altitude (meters)
    private fun pressureToAltitude(p: Float): Double {
        val ratio = (p / P0).toDouble()
        val exponent = 1.0 / 5.255
        return 44330.0 * (1.0 - ratio.pow(exponent))
    }
}

// Main UI screen
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AltimeterScreen(
    pressure: Float,
    altitude: Double,
    sensorAvailable: Boolean,
    isSimulating: Boolean,
    onSimulateToggle: (Boolean) -> Unit,
    onSimPressureChange: (Float) -> Unit
) {
    // Background color becomes darker at higher altitudes
    val bgColor = altitudeToColor(altitude)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Main altitude display
        Text(
            text = String.format("%.0f m", altitude),
            fontSize = 48.sp,
            color = Color.White
        )

        // Pressure display
        Text(
            text = String.format("%.2f hPa", pressure),
            fontSize = 18.sp,
            color = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Sensor availability information
        if (!sensorAvailable) {
            Text(
                "No pressure sensor, please use simulation mode.",
                color = Color.Yellow
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Simulation mode toggle
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Simulation Mode", color = Color.White)
            Switch(checked = isSimulating, onCheckedChange = onSimulateToggle)
        }

        // Simulation controls
        if (isSimulating) {
            Spacer(Modifier.height(16.dp))
            Text("Adjust pressure slider:", color = Color.White)
            Slider(
                value = pressure,
                onValueChange = { onSimPressureChange(it) },
                // Pressure range for 0m – ~9000m
                valueRange = 300f..1013.25f,

                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// Convert altitude to background color
private fun altitudeToColor(alt: Double): Color {
    val clamped = alt.coerceIn(0.0, 9000.0)
    val t = (clamped / 9000.0).toFloat()  // 0 = low altitude, 1 = high

    return when {
        t < 0.33f -> Color(0xFF87CEEB)  // Light blue
        t < 0.66f -> Color(0xFF4682B4)  // Medium blue
        else -> Color(0xFF0B1A4A)       // Dark blue
    }
}
