import CoreBluetooth
import Foundation

public enum BLEConnectionState: Equatable {
    case idle
    case scanning
    case connecting
    case connected
    case connectedNoData
    case failed(String)
}

public final class BLECentralManager: NSObject {
    public private(set) var state: BLEConnectionState = .idle
    public private(set) var batteryLevel: Int?

    private let queue = DispatchQueue(label: "com.example.sensorbridge.ble", qos: .userInitiated)
    private let fileWriter: SensorFileWriter?
    private lazy var central = CBCentralManager(delegate: self, queue: queue)
    private var targetPeripheral: CBPeripheral?
    private var timeSyncRequestCharacteristic: CBCharacteristic?
    private var lastDataAt: Date?

    public init(fileWriter: SensorFileWriter? = nil) {
        self.fileWriter = fileWriter
        super.init()
        _ = central
    }

    public func startScanning() {
        queue.async {
            guard self.central.state == .poweredOn else {
                self.state = .scanning
                return
            }
            self.state = .scanning
            self.central.scanForPeripherals(withServices: nil, options: [CBCentralManagerScanOptionAllowDuplicatesKey: false])
        }
    }

    public func stop() {
        queue.async {
            self.central.stopScan()
            if let peripheral = self.targetPeripheral {
                self.central.cancelPeripheralConnection(peripheral)
            }
            self.targetPeripheral = nil
            self.timeSyncRequestCharacteristic = nil
            self.state = .idle
            self.fileWriter?.stopPeriodicFlush()
        }
    }

    public func requestTimeSync() {
        guard let peripheral = targetPeripheral,
              let characteristic = timeSyncRequestCharacteristic else {
            return
        }
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        peripheral.writeValue(Data(String(nowMs).utf8), for: characteristic, type: .withResponse)
    }

    private func handleNotification(_ data: Data, characteristic: CBCharacteristic) {
        lastDataAt = Date()
        state = .connected

        do {
            switch characteristic.uuid {
            case SensorBridgeProtocol.ppgCharacteristicUUID:
                fileWriter?.append(ppg: try PacketDecoder.decodePPG(data))
            case SensorBridgeProtocol.accelCharacteristicUUID:
                fileWriter?.append(accel: try PacketDecoder.decodeAccel(data))
            case SensorBridgeProtocol.edaCharacteristicUUID:
                fileWriter?.append(eda: try PacketDecoder.decodeEDA(data))
            case SensorBridgeProtocol.timeSyncResponseCharacteristicUUID:
                let response = try PacketDecoder.decodeTimeSyncResponse(data)
                fileWriter?.clockOffsetMs = response.peripheralTimeMs - response.centralTimeMs
            case SensorBridgeProtocol.batteryCharacteristicUUID:
                batteryLevel = data.first.map(Int.init)
            default:
                break
            }
        } catch {
            state = .failed("Failed to decode \(characteristic.uuid.uuidString): \(error)")
        }
    }
}

extension BLECentralManager: CBCentralManagerDelegate {
    public func centralManagerDidUpdateState(_ central: CBCentralManager) {
        if central.state == .poweredOn, state == .scanning {
            central.scanForPeripherals(withServices: nil, options: [CBCentralManagerScanOptionAllowDuplicatesKey: false])
        }
    }

    public func centralManager(
        _ central: CBCentralManager,
        didDiscover peripheral: CBPeripheral,
        advertisementData: [String: Any],
        rssi RSSI: NSNumber
    ) {
        let localName = advertisementData[CBAdvertisementDataLocalNameKey] as? String
        let name = localName ?? peripheral.name ?? ""
        guard name.hasPrefix(SensorBridgeProtocol.advertisedNamePrefix) else {
            return
        }

        targetPeripheral = peripheral
        peripheral.delegate = self
        state = .connecting
        central.stopScan()
        central.connect(peripheral)
    }

    public func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        peripheral.discoverServices([SensorBridgeProtocol.serviceUUID])
    }

    public func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        state = .failed(error?.localizedDescription ?? "Failed to connect")
    }

    public func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        state = error == nil ? .idle : .failed(error?.localizedDescription ?? "Disconnected")
    }
}

extension BLECentralManager: CBPeripheralDelegate {
    public func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        if let error {
            state = .failed(error.localizedDescription)
            return
        }

        peripheral.services?
            .filter { $0.uuid == SensorBridgeProtocol.serviceUUID }
            .forEach {
                peripheral.discoverCharacteristics([
                    SensorBridgeProtocol.edaCharacteristicUUID,
                    SensorBridgeProtocol.ppgCharacteristicUUID,
                    SensorBridgeProtocol.accelCharacteristicUUID,
                    SensorBridgeProtocol.eventCharacteristicUUID,
                    SensorBridgeProtocol.timeSyncRequestCharacteristicUUID,
                    SensorBridgeProtocol.timeSyncResponseCharacteristicUUID,
                    SensorBridgeProtocol.batteryCharacteristicUUID
                ], for: $0)
            }
    }

    public func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        if let error {
            state = .failed(error.localizedDescription)
            return
        }

        for characteristic in service.characteristics ?? [] {
            switch characteristic.uuid {
            case SensorBridgeProtocol.timeSyncRequestCharacteristicUUID:
                timeSyncRequestCharacteristic = characteristic
            case SensorBridgeProtocol.edaCharacteristicUUID,
                 SensorBridgeProtocol.ppgCharacteristicUUID,
                 SensorBridgeProtocol.accelCharacteristicUUID,
                 SensorBridgeProtocol.eventCharacteristicUUID,
                 SensorBridgeProtocol.timeSyncResponseCharacteristicUUID,
                 SensorBridgeProtocol.batteryCharacteristicUUID:
                peripheral.setNotifyValue(true, for: characteristic)
            default:
                break
            }
        }

        state = .connectedNoData
        fileWriter?.startPeriodicFlush()
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) { [weak self] in
            self?.requestTimeSync()
        }
    }

    public func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        if let error {
            state = .failed(error.localizedDescription)
            return
        }
        guard let data = characteristic.value else {
            return
        }
        handleNotification(data, characteristic: characteristic)
    }
}

