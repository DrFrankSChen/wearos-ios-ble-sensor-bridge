# Wear OS to iOS BLE Sensor Bridge

A minimal reference implementation for streaming wearable sensor data from a Wear OS BLE peripheral to an iOS BLE central.

## Overview

The repository implements a two-app BLE bridge. The Wear OS sender acts as the BLE peripheral: it collects wearable sensor samples, wraps and encodes them into protocol packets, and streams them as BLE notifications. The iOS receiver acts as the BLE central: it scans for the watch, connects, subscribes to sensor characteristics, decodes incoming packets, buffers samples, and periodically writes local CSV files.

![Overview of the Wear OS to iOS BLE sensor bridge](docs/figures/repository-overview.png)

## What This Shows

- Wear OS app acting as a BLE peripheral/GATT server.
- iOS app/module acting as a BLE central.
- Custom service and characteristic discovery.
- Notification-based sensor streaming.
- Compact binary packet encoding for 25 Hz PPG and accelerometer streams.
- JSON packet handling for low-rate EDA data.
- Five-attempt NTP-inspired BLE time sync request/response pattern.
- Temporary buffering and periodic CSV persistence on the iOS side.
- Synthetic sample data and decoder tests.

## Repository Layout

```text
wearos-ios-ble-sensor-bridge/
  docs/
    architecture.md
    ble_protocol.md
    packet_format.md
    troubleshooting.md
  wearos_sender/
    src/main/java/com/example/sensorbridge/wear/
      MainActivity.kt
      SensorStreamingService.kt
      WearBlePeripheral.kt
      MockSensorSource.kt
      SensorPacketEncoder.kt
      SensorSample.kt
  ios_receiver/
    Package.swift
    SensorBridgeReceiver/
      BLECentralManager.swift
      SensorBridgeProtocol.swift
      SensorFileWriter.swift
      SensorPacket.swift
      PacketDecoder.swift
    Tests/
      PacketDecoderTests.swift
  samples/
    synthetic_accel.csv
    synthetic_eda.csv
    synthetic_packet.hex
    synthetic_ppg.csv
  tests/scripts/
    validate_synthetic_packet.py
```

## Quick Start

### iOS Decoder Tests

```bash
cd ios_receiver
swift test
```

### Synthetic Packet Validation

```bash
python3 tests/scripts/validate_synthetic_packet.py samples/synthetic_packet.hex
```

The CSV files in `samples/` represent receiver-side buffered output written to local files. They are not input files for the Wear OS sender. The Wear OS sender uses `MockSensorSource` to generate synthetic samples at runtime.

### Wear OS Sender

The Wear OS code is a minimal Android app module that streams synthetic sensor data over BLE. Integrate `wearos_sender` into an Android Studio project or use it as a reference module for a Wear OS app.

The default sender uses `MockSensorSource`. Real watch sensor acquisition should be implemented separately using the official Samsung Health Sensor SDK documentation:

https://developer.samsung.com/health/sensor/overview.html

This repository does not include Samsung SDK binaries or SDK-dependent source.

## BLE Summary

The peripheral advertises with the local name prefix `SensorBridgeWatch`. The central scans by name, connects, discovers the custom service, and subscribes to notifications.

| Stream | Characteristic | Payload |
| --- | --- | --- |
| EDA | `87654321-4321-4321-4321-cba987654321` | UTF-8 JSON |
| PPG | `11111111-2222-3333-4444-555555555555` | Little-endian binary block |
| Accelerometer | `22222222-3333-4444-5555-666666666666` | Little-endian binary block |
| Event | `12341234-2222-3333-4444-987654321cba` | UTF-8 JSON |
| Time sync request | `99999999-8888-7777-6666-555555555555` | UTF-8 timestamp write |
| Time sync response | `88888888-7777-6666-5555-444444444444` | UTF-8 JSON notification |
| Battery | `aaaa1111-bbbb-2222-cccc-333333333333` | 1 byte percent |

See [docs/ble_protocol.md](docs/ble_protocol.md) and [docs/packet_format.md](docs/packet_format.md) for details.

## Privacy

All sample files are synthetic. No real health data, personally identifiable information, or proprietary SDK code is included in this repository. The sample data and code are intended for demonstration and testing purposes only.

## Note

This repository does not claim background-mode reliability, production deployment readiness, or compatibility across all Wear OS/iOS versions.