import Foundation

public struct PPGSample: Equatable {
    public let timestampMs: Int64
    public let green: Int32
    public let ir: Int32
    public let red: Int32

    public init(timestampMs: Int64, green: Int32, ir: Int32, red: Int32) {
        self.timestampMs = timestampMs
        self.green = green
        self.ir = ir
        self.red = red
    }
}

public struct AccelSample: Equatable {
    public let timestampMs: Int64
    public let x: Int32
    public let y: Int32
    public let z: Int32

    public init(timestampMs: Int64, x: Int32, y: Int32, z: Int32) {
        self.timestampMs = timestampMs
        self.x = x
        self.y = y
        self.z = z
    }
}

public struct EDASample: Equatable {
    public let timestampMs: Int64
    public let microsiemens: Double
    public let status: Int

    public init(timestampMs: Int64, microsiemens: Double, status: Int) {
        self.timestampMs = timestampMs
        self.microsiemens = microsiemens
        self.status = status
    }
}

public struct TimeSyncResponse: Decodable, Equatable {
    public let centralTimeMs: Int64
    public let peripheralTimeMs: Int64

    enum CodingKeys: String, CodingKey {
        case centralTimeMs = "central_time_ms"
        case peripheralTimeMs = "peripheral_time_ms"
    }
}

public struct EDAEnvelope: Decodable, Equatable {
    public let timestampMs: Int64
    public let readings: [EDASampleEnvelope]

    enum CodingKeys: String, CodingKey {
        case timestampMs = "timestamp_ms"
        case readings
    }
}

public struct EDASampleEnvelope: Decodable, Equatable {
    public let timestampMs: Int64
    public let microsiemens: Double
    public let status: Int

    enum CodingKeys: String, CodingKey {
        case timestampMs = "timestamp_ms"
        case microsiemens
        case status
    }

    var sample: EDASample {
        EDASample(timestampMs: timestampMs, microsiemens: microsiemens, status: status)
    }
}

