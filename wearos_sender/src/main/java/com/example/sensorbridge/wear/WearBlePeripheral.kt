package com.example.sensorbridge.wear

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.BatteryManager
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.CopyOnWriteArraySet
import java.util.UUID

class WearBlePeripheral(private val context: Context) {
    companion object {
        private const val TAG = "SensorBridgeBLE"
        private const val ADVERTISED_NAME = "SensorBridgeWatch"

        val SERVICE_UUID: UUID = UUID.fromString("12345678-1234-1234-1234-123456789abc")
        val EDA_UUID: UUID = UUID.fromString("87654321-4321-4321-4321-cba987654321")
        val PPG_UUID: UUID = UUID.fromString("11111111-2222-3333-4444-555555555555")
        val ACCEL_UUID: UUID = UUID.fromString("22222222-3333-4444-5555-666666666666")
        val EVENT_UUID: UUID = UUID.fromString("12341234-2222-3333-4444-987654321cba")
        val TIME_SYNC_UUID: UUID = UUID.fromString("99999999-8888-7777-6666-555555555555")
        val TIME_SYNC_RESPONSE_UUID: UUID = UUID.fromString("88888888-7777-6666-5555-444444444444")
        val BATTERY_UUID: UUID = UUID.fromString("aaaa1111-bbbb-2222-cccc-333333333333")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter

    private var gattServer: BluetoothGattServer? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private val subscribedDevices = CopyOnWriteArraySet<BluetoothDevice>()

    private var edaCharacteristic: BluetoothGattCharacteristic? = null
    private var ppgCharacteristic: BluetoothGattCharacteristic? = null
    private var accelCharacteristic: BluetoothGattCharacteristic? = null
    private var eventCharacteristic: BluetoothGattCharacteristic? = null
    private var timeSyncResponseCharacteristic: BluetoothGattCharacteristic? = null
    private var batteryCharacteristic: BluetoothGattCharacteristic? = null

    val hasSubscribers: Boolean
        get() = subscribedDevices.isNotEmpty()

    private val callback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice?, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_DISCONNECTED && device != null) {
                subscribedDevices.remove(device)
            }
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice?,
            requestId: Int,
            descriptor: BluetoothGattDescriptor?,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?
        ) {
            if (descriptor?.uuid == CCCD_UUID && device != null) {
                val enabled = value?.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == true ||
                    value?.contentEquals(BluetoothGattDescriptor.ENABLE_INDICATION_VALUE) == true
                if (enabled) subscribedDevices.add(device) else subscribedDevices.remove(device)
                if (responseNeeded) {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
                }
            } else if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice?,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic?,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?
        ) {
            when (characteristic?.uuid) {
                TIME_SYNC_UUID -> {
                    val centralTimeMs = value?.toString(Charsets.UTF_8)?.trim()?.toLongOrNull()
                    if (centralTimeMs != null) {
                        notifyCharacteristic(
                            timeSyncResponseCharacteristic,
                            SensorPacketEncoder.encodeTimeSyncResponse(
                                centralTimeMs = centralTimeMs,
                                peripheralTimeMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
                BATTERY_UUID -> {
                    val command = value?.toString(Charsets.UTF_8)?.trim()
                    if (command.equals("battery", ignoreCase = true)) {
                        notifyCharacteristic(batteryCharacteristic, byteArrayOf(readBatteryPercent().toByte()))
                    }
                }
            }

            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) return
        if (!hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) return
        if (!hasPermission(Manifest.permission.BLUETOOTH_ADVERTISE)) return

        adapter.name = ADVERTISED_NAME
        openGattServer()
        startAdvertising(adapter)
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        bluetoothAdapter?.bluetoothLeAdvertiser?.let { advertiser ->
            advertiseCallback?.let(advertiser::stopAdvertising)
        }
        advertiseCallback = null
        gattServer?.close()
        gattServer = null
        subscribedDevices.clear()
    }

    fun notifyPpg(packet: ByteArray) = notifyCharacteristic(ppgCharacteristic, packet)
    fun notifyAccel(packet: ByteArray) = notifyCharacteristic(accelCharacteristic, packet)
    fun notifyEda(packet: ByteArray) = notifyCharacteristic(edaCharacteristic, packet)

    fun notifyEvent(event: String) {
        notifyCharacteristic(eventCharacteristic, event.toByteArray(Charsets.UTF_8))
    }

    @SuppressLint("MissingPermission")
    private fun openGattServer() {
        gattServer = bluetoothManager.openGattServer(context, callback) ?: return
        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)

        edaCharacteristic = notifyReadCharacteristic(EDA_UUID).also(service::addCharacteristic)
        ppgCharacteristic = notifyReadCharacteristic(PPG_UUID).also(service::addCharacteristic)
        accelCharacteristic = notifyReadCharacteristic(ACCEL_UUID).also(service::addCharacteristic)
        eventCharacteristic = notifyOnlyCharacteristic(EVENT_UUID).also(service::addCharacteristic)
        timeSyncResponseCharacteristic = notifyOnlyCharacteristic(TIME_SYNC_RESPONSE_UUID).also(service::addCharacteristic)
        batteryCharacteristic = batteryCharacteristic().also(service::addCharacteristic)

        val timeSyncCharacteristic = BluetoothGattCharacteristic(
            TIME_SYNC_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE
        )
        service.addCharacteristic(timeSyncCharacteristic)

        gattServer?.addService(service)
    }

    @SuppressLint("MissingPermission")
    private fun startAdvertising(adapter: BluetoothAdapter) {
        val advertiser = adapter.bluetoothLeAdvertiser ?: return
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setTimeout(0)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .build()

        advertiseCallback = object : AdvertiseCallback() {
            override fun onStartFailure(errorCode: Int) {
                Log.e(TAG, "BLE advertising failed: $errorCode")
            }
        }
        advertiser.startAdvertising(settings, data, advertiseCallback)
    }

    private fun notifyReadCharacteristic(uuid: UUID): BluetoothGattCharacteristic {
        return BluetoothGattCharacteristic(
            uuid,
            BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ
        ).apply { addDescriptor(cccd()) }
    }

    private fun notifyOnlyCharacteristic(uuid: UUID): BluetoothGattCharacteristic {
        return BluetoothGattCharacteristic(
            uuid,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            0
        ).apply { addDescriptor(cccd()) }
    }

    private fun batteryCharacteristic(): BluetoothGattCharacteristic {
        return BluetoothGattCharacteristic(
            BATTERY_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ or
                BluetoothGattCharacteristic.PROPERTY_NOTIFY or
                BluetoothGattCharacteristic.PROPERTY_WRITE or
                BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_READ or BluetoothGattCharacteristic.PERMISSION_WRITE
        ).apply { addDescriptor(cccd()) }
    }

    private fun cccd(): BluetoothGattDescriptor {
        return BluetoothGattDescriptor(
            CCCD_UUID,
            BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE
        )
    }

    @SuppressLint("MissingPermission")
    private fun notifyCharacteristic(characteristic: BluetoothGattCharacteristic?, payload: ByteArray) {
        val target = characteristic ?: return
        subscribedDevices.forEach { device ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gattServer?.notifyCharacteristicChanged(device, target, false, payload)
            } else {
                @Suppress("DEPRECATION")
                target.value = payload
                @Suppress("DEPRECATION")
                gattServer?.notifyCharacteristicChanged(device, target, false)
            }
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun readBatteryPercent(): Int {
        return try {
            val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        } catch (_: Exception) {
            0
        }
    }
}
