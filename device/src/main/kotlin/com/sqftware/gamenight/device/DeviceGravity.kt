package com.sqftware.gamenight.device

import android.app.Activity
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import com.sqftware.gamenight.platform.Gravity
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/** How much of each new reading of an accelerometer counts, which feels every shake of the hand as well as which way is up: as much as settles in about a tick. */
private const val SMOOTHING = 0.5f

/** The phone's gravity sensor, which works out up from all its sensors, or else its accelerometer, smoothed, as the screen of [activity] is turned. */
class DeviceGravity(private val activity: Activity) : Gravity {
    private val sensors = activity.getSystemService(SensorManager::class.java)
    private val sensor = sensors?.run { getDefaultSensor(Sensor.TYPE_GRAVITY) ?: getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }

    override val up: Flow<Gravity.Up>? = sensor?.let { sensor ->
        callbackFlow {
            val turned = activity.requestedOrientation
            // It stays so while this is collected
            val rotation = activity.display.rotation
            val smoothing = if (sensor.type == Sensor.TYPE_GRAVITY) 1f else SMOOTHING
            var felt: FloatArray? = null
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val now = event.values
                    val was = felt ?: now

                    felt = FloatArray(3) { was[it] + (now[it] - was[it]) * smoothing }.also { trySend(onScreen(it, rotation)) }
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }

            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
            sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            awaitClose {
                sensors.unregisterListener(listener)
                activity.requestedOrientation = turned
            }
        }.conflate()
    }

    /** The sensor's axes are the phone's as it is held upright, which the screen's are not once it is turned. */
    private fun onScreen(felt: FloatArray, rotation: Int): Gravity.Up {
        val (x, y, z) = felt

        return when (rotation) {
            Surface.ROTATION_90 -> Gravity.Up(-y, x, z)
            Surface.ROTATION_180 -> Gravity.Up(-x, -y, z)
            Surface.ROTATION_270 -> Gravity.Up(y, -x, z)
            else -> Gravity.Up(x, y, z)
        }
    }
}
