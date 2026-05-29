# Wear OS Sender

This module is a minimal Wear OS BLE peripheral reference implementation.

It streams synthetic data from `MockSensorSource` through `WearBlePeripheral`. Real watch sensor acquisition should be implemented behind the `SensorSource` interface and should feed normalized samples into `SensorPacketEncoder`.

Samsung Health Sensor SDK docs:

https://developer.samsung.com/health/sensor/overview.html

No Samsung SDK binaries or SDK-dependent source files are included in this repository.

## Key Files

- `SensorStreamingService.kt`: foreground service that starts BLE and mock sensor streaming.
- `WearBlePeripheral.kt`: GATT server, advertising, characteristics, subscriptions, notifications.
- `MockSensorSource.kt`: synthetic PPG, accelerometer, and EDA generation.
- `SensorPacketEncoder.kt`: binary packet and JSON payload encoding.

