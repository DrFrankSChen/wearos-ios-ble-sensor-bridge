# Architecture

The bridge has two roles:

1. A Wear OS peripheral that owns sensor acquisition, packet encoding, GATT service setup, and notifications.
2. An iOS central that scans, connects, subscribes, decodes packets, buffers rows, and periodically writes local CSV files.

```mermaid
flowchart LR
    A["Wear OS sensor source"] --> B["Packet encoder"]
    B --> C["BLE GATT server"]
    C -->|Notifications| D["iOS BLE central"]
    D --> E["Packet decoder"]
    E --> F["CSV buffer"]
    F -->|Periodic flush| G["Local files"]
```

## Wear OS Sender

The public implementation uses `MockSensorSource` so the project can be reviewed without proprietary SDK setup or hardware-specific dependencies. The sensor source emits:

- PPG samples at 25 Hz.
- Accelerometer samples at 25 Hz.
- EDA samples at 1 Hz.

`SensorPacketEncoder` batches high-rate streams into compact binary blocks. `WearBlePeripheral` owns the BLE service, characteristics, advertising, subscriptions, and notifications.

The sample CSV files in `samples/` are examples of receiver-side persisted output. They are not used by `MockSensorSource`.

## iOS Receiver

`BLECentralManager` scans for peripherals whose advertised name starts with `SensorBridgeWatch`. After connection, it discovers the bridge service and subscribes to all notification characteristics.

Incoming notifications are decoded by `PacketDecoder` and converted to rows by `SensorFileWriter`. `SensorFileWriter` buffers rows in memory and flushes CSV files on a timer.

## Real Sensor Integration

Real Galaxy Watch sensor access is intentionally left outside this repository. Add it behind the same sensor-source boundary used by `MockSensorSource`, then feed normalized samples into the existing packet encoder.

Samsung Health Sensor SDK documentation:

https://developer.samsung.com/health/sensor/overview.html
