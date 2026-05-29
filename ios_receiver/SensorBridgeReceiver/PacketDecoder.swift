import Foundation

public enum PacketDecoderError: Error, Equatable {
    case invalidPacketSize(actual: Int, expected: Int)
    case invalidJSON
}

public enum PacketDecoder {
    public static func decodePPG(_ data: Data) throws -> [PPGSample] {
        try decodeHighRatePacket(data) { timestampMs, first, second, third in
            PPGSample(timestampMs: timestampMs, green: first, ir: second, red: third)
        }
    }

    public static func decodeAccel(_ data: Data) throws -> [AccelSample] {
        try decodeHighRatePacket(data) { timestampMs, first, second, third in
            AccelSample(timestampMs: timestampMs, x: first, y: second, z: third)
        }
    }

    public static func decodeEDA(_ data: Data) throws -> [EDASample] {
        do {
            let envelope = try JSONDecoder().decode(EDAEnvelope.self, from: data)
            return envelope.readings.map(\.sample)
        } catch {
            throw PacketDecoderError.invalidJSON
        }
    }

    public static func decodeTimeSyncResponse(_ data: Data) throws -> TimeSyncResponse {
        do {
            return try JSONDecoder().decode(TimeSyncResponse.self, from: data)
        } catch {
            throw PacketDecoderError.invalidJSON
        }
    }

    private static func decodeHighRatePacket<Sample>(
        _ data: Data,
        makeSample: (Int64, Int32, Int32, Int32) -> Sample
    ) throws -> [Sample] {
        let expected = SensorBridgeProtocol.highRatePacketByteCount
        guard data.count == expected else {
            throw PacketDecoderError.invalidPacketSize(actual: data.count, expected: expected)
        }

        var offset = 0
        let blockTimestamp = Int64(bitPattern: readUInt64(data, offset: &offset))
        let first = readInt32Array(data, offset: &offset, count: SensorBridgeProtocol.highRateSampleCount)
        let second = readInt32Array(data, offset: &offset, count: SensorBridgeProtocol.highRateSampleCount)
        let third = readInt32Array(data, offset: &offset, count: SensorBridgeProtocol.highRateSampleCount)

        return (0..<SensorBridgeProtocol.highRateSampleCount).map { index in
            let timestampMs = blockTimestamp + Int64(index) * SensorBridgeProtocol.highRateSampleIntervalMs
            return makeSample(timestampMs, first[index], second[index], third[index])
        }
    }

    private static func readUInt64(_ data: Data, offset: inout Int) -> UInt64 {
        let value = data.withUnsafeBytes { rawBuffer -> UInt64 in
            let base = rawBuffer.baseAddress!.advanced(by: offset)
            return base.loadUnaligned(as: UInt64.self)
        }
        offset += MemoryLayout<UInt64>.size
        return UInt64(littleEndian: value)
    }

    private static func readInt32Array(_ data: Data, offset: inout Int, count: Int) -> [Int32] {
        var values: [Int32] = []
        values.reserveCapacity(count)
        for _ in 0..<count {
            let value = data.withUnsafeBytes { rawBuffer -> Int32 in
                let base = rawBuffer.baseAddress!.advanced(by: offset)
                return base.loadUnaligned(as: Int32.self)
            }
            offset += MemoryLayout<Int32>.size
            values.append(Int32(littleEndian: value))
        }
        return values
    }
}

