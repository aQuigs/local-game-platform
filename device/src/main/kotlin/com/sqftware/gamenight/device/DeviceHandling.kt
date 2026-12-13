package com.sqftware.gamenight.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.sqftware.gamenight.platform.Handled
import com.sqftware.gamenight.platform.Handling
import com.sqftware.gamenight.platform.HandlingReader
import kotlin.time.Duration.Companion.nanoseconds
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

/** Felt by the gyroscope and the accelerometer, which run only while it is followed. */
class DeviceHandling(private val context: Context) : Handling {
    override fun handled() = callbackFlow<Handled> {
        val sensors = context.getSystemService(SensorManager::class.java)
        val reader = HandlingReader()

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val at = event.timestamp.nanoseconds
                val (x, y, z) = event.values.map { it.toDouble() }
                val handled = if (event.sensor.type == Sensor.TYPE_GYROSCOPE) reader.turning(at, Math.toDegrees(y), Math.toDegrees(z)) else reader.moving(at, listOf(x, y, z))

                handled?.let { trySend(it) }
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }

        for (type in listOf(Sensor.TYPE_GYROSCOPE, Sensor.TYPE_LINEAR_ACCELERATION)) {
            sensors.getDefaultSensor(type)?.let { sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        }
        awaitClose { sensors.unregisterListener(listener) }
    }
}
