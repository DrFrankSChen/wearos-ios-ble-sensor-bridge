package com.example.sensorbridge.wear

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class MockSensorSource : SensorSource {
    private var scope: CoroutineScope? = null
    private var ppgJob: Job? = null
    private var accelJob: Job? = null
    private var edaJob: Job? = null

    override fun start(listener: SensorSourceListener) {
        stop()
        val newScope = CoroutineScope(Dispatchers.Default)
        scope = newScope

        ppgJob = newScope.launch {
            var index = 0
            while (isActive) {
                val now = System.currentTimeMillis()
                val wave = sin(index * 2.0 * PI / 25.0)
                listener.onPpgSample(
                    PpgSample(
                        timestampMs = now,
                        green = 51_000 + (wave * 140).toInt(),
                        ir = 60_000 + (wave * 90).toInt(),
                        red = 49_000 + (wave * 70).toInt()
                    )
                )
                index += 1
                delay(40)
            }
        }

        accelJob = newScope.launch {
            var index = 0
            while (isActive) {
                val now = System.currentTimeMillis()
                listener.onAccelSample(
                    AccelSample(
                        timestampMs = now,
                        x = (sin(index * 0.31) * 40).toInt(),
                        y = (sin(index * 0.27) * 35).toInt(),
                        z = 4090 + (sin(index * 0.19) * 18).toInt()
                    )
                )
                index += 1
                delay(40)
            }
        }

        edaJob = newScope.launch {
            var index = 0
            while (isActive) {
                val now = System.currentTimeMillis()
                listener.onEdaSample(
                    EdaSample(
                        timestampMs = now,
                        microsiemens = 0.42 + sin(index * 0.15) * 0.03,
                        status = 0
                    )
                )
                index += 1
                delay(1000)
            }
        }
    }

    override fun stop() {
        ppgJob?.cancel()
        accelJob?.cancel()
        edaJob?.cancel()
        scope?.cancel()
        ppgJob = null
        accelJob = null
        edaJob = null
        scope = null
    }
}

