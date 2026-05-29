package com.example.sensorbridge.wear

data class PpgSample(
    val timestampMs: Long,
    val green: Int,
    val ir: Int,
    val red: Int
)

data class AccelSample(
    val timestampMs: Long,
    val x: Int,
    val y: Int,
    val z: Int
)

data class EdaSample(
    val timestampMs: Long,
    val microsiemens: Double,
    val status: Int
)

interface SensorSource {
    fun start(listener: SensorSourceListener)
    fun stop()
}

interface SensorSourceListener {
    fun onPpgSample(sample: PpgSample)
    fun onAccelSample(sample: AccelSample)
    fun onEdaSample(sample: EdaSample)
}

