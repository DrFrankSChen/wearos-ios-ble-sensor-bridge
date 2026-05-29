# BLE Protocol

## Discovery

The Wear OS peripheral advertises a local name with this prefix:

```text
SensorBridgeWatch
```

The iOS central scans without a service filter, matches by local name prefix, connects, then verifies the custom GATT service. 

For production-style deployments, scanning by advertised service UUID is usually preferable when the peripheral includes the service UUID in advertising data.

## Service

```text
12345678-1234-1234-1234-123456789abc
```

## Characteristics

| Name | UUID | Properties | Payload |
| --- | --- | --- | --- |
| EDA | `87654321-4321-4321-4321-cba987654321` | Read, Notify | UTF-8 JSON |
| PPG | `11111111-2222-3333-4444-555555555555` | Read, Notify | Binary packet |
| Accelerometer | `22222222-3333-4444-5555-666666666666` | Read, Notify | Binary packet |
| Event | `12341234-2222-3333-4444-987654321cba` | Notify | UTF-8 JSON |
| NTP time sync request | `99999999-8888-7777-6666-555555555555` | Write, Write Without Response | UTF-8 timestamp |
| NTP time sync response | `88888888-7777-6666-5555-444444444444` | Notify | UTF-8 JSON |
| Battery | `aaaa1111-bbbb-2222-cccc-333333333333` | Read, Notify, Write | 1 byte percent or command write |

All notifiable characteristics use the standard Client Characteristic Configuration Descriptor:

```text
00002902-0000-1000-8000-00805f9b34fb
```

## Notification Flow

1. iOS scans for `SensorBridgeWatch`.
2. iOS connects to the peripheral.
3. iOS discovers service `12345678-1234-1234-1234-123456789abc`.
4. iOS discovers characteristics.
5. iOS enables notifications.
6. Wear OS starts sending packets only when at least one central has subscribed.
7. iOS decodes packets and appends rows to local buffers.
8. iOS flushes buffers to CSV periodically.

The high-rate PPG and accelerometer characteristics use 308-byte binary notification payloads. In this bridge, iOS is the central; CoreBluetooth automatically negotiates the optimal ATT MTU during connection. The Wear OS peripheral can confirm the negotiated value by logging `BluetoothGattServerCallback.onMtuChanged(device, mtu)`.

## NTP-inspired BLE time sync

The bridge uses an NTP-inspired BLE time sync flow. The iOS central writes its current Unix timestamp in milliseconds to the time sync request characteristic, and the Wear OS peripheral immediately responds with both the central timestamp it received and the peripheral timestamp at response time.

Example request:

```text
1710000000123
```

The peripheral responds on the time sync response characteristic:

```json
{"central_time_ms":1710000000123,"peripheral_time_ms":1710000000138}
```

The receiver can combine the request send time, response receive time, and response payload to estimate round-trip delay and clock offset.

Use these four timestamps:

| Symbol | Meaning | Clock |
| --- | --- | --- |
| `t0` | iOS timestamp immediately before writing the request | iOS |
| `t1` | Wear OS timestamp when the request is handled | Wear OS |
| `t2` | Wear OS timestamp when the response is sent | Wear OS |
| `t3` | iOS timestamp when the response notification is received | iOS |

The simplified implementation in this repo returns `central_time_ms` and `peripheral_time_ms`, equivalent to `t0` and `t2` when the watch responds immediately. A fuller NTP-style response can include both `t1` and `t2`; for this BLE flow they are usually very close.

Round-trip time:

```text
rtt_ms = t3 - t0
```

One-way BLE delay estimate:

```text
delay_ms = rtt_ms / 2
```

Estimated watch-vs-iOS clock offset:

```text
offset_ms = t2 - t0 - delay_ms
```

Interpretation:

```text
positive offset_ms = Wear OS clock is ahead of iOS
negative offset_ms = Wear OS clock is behind iOS
```

When writing sensor rows, the receiver converts watch timestamps into the iOS timebase:

```text
adjusted_timestamp_ms = peripheral_sample_timestamp_ms - offset_ms
```

For better stability, each NTP sync run performs five attempts, waits about 2 seconds between attempts, averages the five offsets, and stores the rounded average as `clock_offset_ms`. For noisier BLE environments, you can additionally discard high-RTT outliers before averaging.

## Battery

The battery characteristic notifies a single byte in the range `0...100`.

The central may write this ASCII command to request an immediate update:

```text
battery
```
