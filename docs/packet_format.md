# Packet Format

The bridge uses JSON for low-rate EDA data and compact little-endian binary blocks for 25 Hz streams.

## Binary PPG Packet

PPG packet layout:

```text
UInt64 block_timestamp_ms
Int32  green[25]
Int32  ir[25]
Int32  red[25]
```

Total size:

```text
8 + 25 * 4 * 3 = 308 bytes
```

In the intended bridge configuration, iOS is the BLE central and Wear OS is the GATT peripheral. CoreBluetooth automatically negotiates the optimal ATT MTU during the BLE connection process, based on the peer device and link conditions. The tested iOS-central path supports this 308-byte notification payload. For additional hardware validation, log `BluetoothGattServerCallback.onMtuChanged(device, mtu)` on the Wear OS side and confirm that the negotiated notification payload capacity is at least 308 bytes. If a target device negotiates a smaller MTU, reduce the block size or split packets into chunks.

Sample timestamp reconstruction:

```text
sample_timestamp_ms = block_timestamp_ms + sample_index * 40
```

This assumes 25 Hz sampling, where each sample is 40 ms apart.

## Binary Accelerometer Packet

Accelerometer packet layout:

```text
UInt64 block_timestamp_ms
Int32  x[25]
Int32  y[25]
Int32  z[25]
```

Total size is also 308 bytes, with the same iOS-central MTU negotiation behavior described above.

The example code stores raw integer values and converts to physical units on the receiver side when writing CSV.

## EDA JSON Packet

EDA packet layout:

```json
{
  "timestamp_ms": 1710000000000,
  "readings": [
    {
      "timestamp_ms": 1710000000000,
      "microsiemens": 0.42,
      "status": 0
    }
  ]
}
```

## CSV Output

The files under `samples/` show receiver-side buffered and written output. They are not used as the Wear OS sensor source. The default Wear OS sender generates live synthetic samples in `MockSensorSource`, then sends those samples over BLE. The receiver decodes notifications, buffers rows, and writes CSV files using these schemas:

PPG:

```text
received_at_unix,peripheral_timestamp_ms,adjusted_timestamp_ms,green,ir,red,clock_offset_ms
```

Accelerometer:

```text
received_at_unix,peripheral_timestamp_ms,adjusted_timestamp_ms,raw_x,raw_y,raw_z,x_mps2,y_mps2,z_mps2,clock_offset_ms
```

EDA:

```text
received_at_unix,peripheral_timestamp_ms,adjusted_timestamp_ms,microsiemens,status,clock_offset_ms
```

`adjusted_timestamp_ms` is computed from the NTP-style BLE time sync offset:

```text
adjusted_timestamp_ms = peripheral_timestamp_ms - clock_offset_ms
```
