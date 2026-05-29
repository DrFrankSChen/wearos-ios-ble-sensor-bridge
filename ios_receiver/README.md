# iOS Receiver

This Swift package contains the BLE central side of the bridge.

It includes:

- BLE scanning and connection logic in `BLECentralManager`.
- Protocol UUIDs in `SensorBridgeProtocol`.
- Binary and JSON decoding in `PacketDecoder`.
- CSV buffering and periodic local writes in `SensorFileWriter`.
- Five-attempt NTP-style clock offset estimation.
- Unit tests for the 308-byte high-rate packet format.

The package is intentionally generic and does not include product app flows, authentication, cloud sync, or private configuration.

## Test

```bash
swift test
```
