package com.example.sensorbridge.wear

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

object SensorPacketEncoder {
    const val HIGH_RATE_PACKET_SAMPLE_COUNT = 25
    const val HIGH_RATE_PACKET_SIZE_BYTES = 8 + HIGH_RATE_PACKET_SAMPLE_COUNT * 4 * 3

    fun encodePpg(samples: List<PpgSample>): ByteArray {
        val packetSamples = samples.take(HIGH_RATE_PACKET_SAMPLE_COUNT)
        val blockTimestamp = packetSamples.firstOrNull()?.timestampMs ?: System.currentTimeMillis()
        val buffer = ByteBuffer.allocate(HIGH_RATE_PACKET_SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)

        buffer.putLong(blockTimestamp)

        val green = IntArray(HIGH_RATE_PACKET_SAMPLE_COUNT)
        val ir = IntArray(HIGH_RATE_PACKET_SAMPLE_COUNT)
        val red = IntArray(HIGH_RATE_PACKET_SAMPLE_COUNT)

        packetSamples.forEachIndexed { index, sample ->
            green[index] = sample.green
            ir[index] = sample.ir
            red[index] = sample.red
        }

        green.forEach(buffer::putInt)
        ir.forEach(buffer::putInt)
        red.forEach(buffer::putInt)

        return buffer.array()
    }

    fun encodeAccel(samples: List<AccelSample>): ByteArray {
        val packetSamples = samples.take(HIGH_RATE_PACKET_SAMPLE_COUNT)
        val blockTimestamp = packetSamples.firstOrNull()?.timestampMs ?: System.currentTimeMillis()
        val buffer = ByteBuffer.allocate(HIGH_RATE_PACKET_SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)

        buffer.putLong(blockTimestamp)

        val x = IntArray(HIGH_RATE_PACKET_SAMPLE_COUNT)
        val y = IntArray(HIGH_RATE_PACKET_SAMPLE_COUNT)
        val z = IntArray(HIGH_RATE_PACKET_SAMPLE_COUNT)

        packetSamples.forEachIndexed { index, sample ->
            x[index] = sample.x
            y[index] = sample.y
            z[index] = sample.z
        }

        x.forEach(buffer::putInt)
        y.forEach(buffer::putInt)
        z.forEach(buffer::putInt)

        return buffer.array()
    }

    fun encodeEda(samples: List<EdaSample>): ByteArray {
        val readings = samples.joinToString(",") { sample ->
            val value = String.format(Locale.US, "%.6f", sample.microsiemens)
            """{"timestamp_ms":${sample.timestampMs},"microsiemens":$value,"status":${sample.status}}"""
        }
        val payload = """{"timestamp_ms":${System.currentTimeMillis()},"readings":[$readings]}"""
        return payload.toByteArray(Charsets.UTF_8)
    }

    fun encodeTimeSyncResponse(centralTimeMs: Long, peripheralTimeMs: Long): ByteArray {
        return """{"central_time_ms":$centralTimeMs,"peripheral_time_ms":$peripheralTimeMs}"""
            .toByteArray(Charsets.UTF_8)
    }
}

