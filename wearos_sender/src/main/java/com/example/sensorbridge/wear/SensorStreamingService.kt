package com.example.sensorbridge.wear

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.util.concurrent.ConcurrentLinkedQueue

class SensorStreamingService : Service(), SensorSourceListener {
    private val peripheral by lazy { WearBlePeripheral(this) }
    private val sensorSource: SensorSource = MockSensorSource()
    private val ppgQueue = ConcurrentLinkedQueue<PpgSample>()
    private val accelQueue = ConcurrentLinkedQueue<AccelSample>()
    private val edaQueue = ConcurrentLinkedQueue<EdaSample>()

    override fun onCreate() {
        super.onCreate()
        startForeground(1, notification())
        peripheral.start()
        sensorSource.start(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        sensorSource.stop()
        peripheral.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onPpgSample(sample: PpgSample) {
        if (!peripheral.hasSubscribers) return
        ppgQueue.add(sample)
        if (ppgQueue.size >= SensorPacketEncoder.HIGH_RATE_PACKET_SAMPLE_COUNT) {
            val batch = pollPpgBatch()
            peripheral.notifyPpg(SensorPacketEncoder.encodePpg(batch))
        }
    }

    override fun onAccelSample(sample: AccelSample) {
        if (!peripheral.hasSubscribers) return
        accelQueue.add(sample)
        if (accelQueue.size >= SensorPacketEncoder.HIGH_RATE_PACKET_SAMPLE_COUNT) {
            val batch = pollAccelBatch()
            peripheral.notifyAccel(SensorPacketEncoder.encodeAccel(batch))
        }
    }

    override fun onEdaSample(sample: EdaSample) {
        if (!peripheral.hasSubscribers) return
        edaQueue.add(sample)
        if (edaQueue.size >= 5) {
            val batch = mutableListOf<EdaSample>()
            repeat(5) { edaQueue.poll()?.let(batch::add) }
            peripheral.notifyEda(SensorPacketEncoder.encodeEda(batch))
        }
    }

    private fun pollPpgBatch(): List<PpgSample> {
        val batch = mutableListOf<PpgSample>()
        repeat(SensorPacketEncoder.HIGH_RATE_PACKET_SAMPLE_COUNT) {
            ppgQueue.poll()?.let(batch::add)
        }
        return batch.sortedBy { it.timestampMs }
    }

    private fun pollAccelBatch(): List<AccelSample> {
        val batch = mutableListOf<AccelSample>()
        repeat(SensorPacketEncoder.HIGH_RATE_PACKET_SAMPLE_COUNT) {
            accelQueue.poll()?.let(batch::add)
        }
        return batch.sortedBy { it.timestampMs }
    }

    private fun notification(): Notification {
        val channelId = "sensor_bridge_sender"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Sensor Bridge Sender",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("Sensor Bridge Sender")
            .setContentText("Streaming synthetic sensor data over BLE")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .build()
    }
}
