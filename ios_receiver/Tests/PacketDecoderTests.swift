import Foundation
import XCTest
@testable import SensorBridgeReceiver

final class PacketDecoderTests: XCTestCase {
    func testDecodePPGPacket() throws {
        let packet = makePacket(timestampMs: 1_710_000_000_000, first: 51_000, second: 60_000, third: 49_000)
        let samples = try PacketDecoder.decodePPG(packet)

        XCTAssertEqual(samples.count, 25)
        XCTAssertEqual(samples[0], PPGSample(timestampMs: 1_710_000_000_000, green: 51_000, ir: 60_000, red: 49_000))
        XCTAssertEqual(samples[24], PPGSample(timestampMs: 1_710_000_000_960, green: 51_024, ir: 60_024, red: 49_024))
    }

    func testDecodeAccelPacket() throws {
        let packet = makePacket(timestampMs: 1_710_000_000_000, first: 10, second: -20, third: 4090)
        let samples = try PacketDecoder.decodeAccel(packet)

        XCTAssertEqual(samples.count, 25)
        XCTAssertEqual(samples[0], AccelSample(timestampMs: 1_710_000_000_000, x: 10, y: -20, z: 4090))
        XCTAssertEqual(samples[24], AccelSample(timestampMs: 1_710_000_000_960, x: 34, y: 4, z: 4114))
    }

    func testRejectsInvalidPacketSize() {
        XCTAssertThrowsError(try PacketDecoder.decodePPG(Data([0x00, 0x01]))) { error in
            XCTAssertEqual(
                error as? PacketDecoderError,
                .invalidPacketSize(actual: 2, expected: SensorBridgeProtocol.highRatePacketByteCount)
            )
        }
    }

    func testDecodeEDAJSON() throws {
        let json = """
        {"timestamp_ms":1710000000000,"readings":[{"timestamp_ms":1710000000000,"microsiemens":0.42,"status":0}]}
        """
        let samples = try PacketDecoder.decodeEDA(Data(json.utf8))
        XCTAssertEqual(samples, [EDASample(timestampMs: 1_710_000_000_000, microsiemens: 0.42, status: 0)])
    }

    private func makePacket(timestampMs: UInt64, first: Int32, second: Int32, third: Int32) -> Data {
        var data = Data()
        data.appendLittleEndian(timestampMs)
        for index in 0..<25 {
            data.appendLittleEndian(first + Int32(index))
        }
        for index in 0..<25 {
            data.appendLittleEndian(second + Int32(index))
        }
        for index in 0..<25 {
            data.appendLittleEndian(third + Int32(index))
        }
        return data
    }
}

private extension Data {
    mutating func appendLittleEndian(_ value: UInt64) {
        var littleEndian = value.littleEndian
        Swift.withUnsafeBytes(of: &littleEndian) { append(contentsOf: $0) }
    }

    mutating func appendLittleEndian(_ value: Int32) {
        var littleEndian = value.littleEndian
        Swift.withUnsafeBytes(of: &littleEndian) { append(contentsOf: $0) }
    }
}
