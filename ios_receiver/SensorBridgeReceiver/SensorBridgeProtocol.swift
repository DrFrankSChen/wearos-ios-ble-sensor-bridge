import CoreBluetooth
import Foundation

public enum SensorBridgeProtocol {
    public static let advertisedNamePrefix = "SensorBridgeWatch"

    public static let serviceUUID = CBUUID(string: "12345678-1234-1234-1234-123456789abc")
    public static let edaCharacteristicUUID = CBUUID(string: "87654321-4321-4321-4321-cba987654321")
    public static let ppgCharacteristicUUID = CBUUID(string: "11111111-2222-3333-4444-555555555555")
    public static let accelCharacteristicUUID = CBUUID(string: "22222222-3333-4444-5555-666666666666")
    public static let eventCharacteristicUUID = CBUUID(string: "12341234-2222-3333-4444-987654321cba")
    public static let timeSyncRequestCharacteristicUUID = CBUUID(string: "99999999-8888-7777-6666-555555555555")
    public static let timeSyncResponseCharacteristicUUID = CBUUID(string: "88888888-7777-6666-5555-444444444444")
    public static let batteryCharacteristicUUID = CBUUID(string: "aaaa1111-bbbb-2222-cccc-333333333333")

    public static let highRateSampleCount = 25
    public static let highRatePacketByteCount = 8 + highRateSampleCount * MemoryLayout<Int32>.size * 3
    public static let highRateSampleIntervalMs: Int64 = 40
}

