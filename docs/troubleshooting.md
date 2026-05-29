# Troubleshooting

## iOS Does Not Discover the Watch

- Confirm Bluetooth is enabled on both devices.
- Confirm the Wear OS sender is running in the foreground.
- Confirm the advertised local name starts with `SensorBridgeWatch`.
- If you change the advertised name, also update `SensorBridgeProtocol.advertisedNamePrefix`.

## iOS Connects But Receives No Data

- Confirm the iOS central subscribed to the PPG, accelerometer, or EDA characteristic.
- Confirm the Wear OS peripheral has at least one subscribed central.
- Confirm the mock sensor source is started.
- Check for MTU-related issues if you modify packet sizes.

## Packet Decoder Fails

- Confirm binary packets are little-endian.
- Confirm PPG and accelerometer packets are 308 bytes for 25 samples.
- Confirm the payload starts with a `UInt64` timestamp in milliseconds.
- If moving beyond the tested iOS-central setup, log the negotiated MTU on the Wear OS side with `BluetoothGattServerCallback.onMtuChanged(device, mtu)` and confirm the notification payload capacity supports 308 bytes.

## Android / Wear OS Permissions

On Android 12 and later, confirm that `BLUETOOTH_ADVERTISE` and `BLUETOOTH_CONNECT` are declared and granted before starting the peripheral. If scanning is added on the Wear OS side, `BLUETOOTH_SCAN` may also be needed.

## Real Galaxy Watch Sensors

This repo does not include Samsung SDK code or binaries. For real sensor acquisition, implement a sensor source using the official Samsung Health Sensor SDK docs:

https://developer.samsung.com/health/sensor/overview.html

Keep the public BLE protocol stable and feed normalized samples into `SensorPacketEncoder`.
