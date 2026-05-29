import Foundation

public final class SensorFileWriter {
    private let outputDirectory: URL
    private let queue = DispatchQueue(label: "com.example.sensorbridge.file-writer", qos: .utility)
    private var buffers: [String: CSVBuffer] = [:]
    private var flushTimer: DispatchSourceTimer?
    public var clockOffsetMs: Int64

    public init(outputDirectory: URL, clockOffsetMs: Int64 = 0) {
        self.outputDirectory = outputDirectory
        self.clockOffsetMs = clockOffsetMs
    }

    public func startPeriodicFlush(interval: TimeInterval = 5.0) {
        stopPeriodicFlush()
        let timer = DispatchSource.makeTimerSource(queue: queue)
        timer.schedule(deadline: .now() + interval, repeating: interval)
        timer.setEventHandler { [weak self] in
            self?.flush()
        }
        flushTimer = timer
        timer.resume()
    }

    public func stopPeriodicFlush() {
        flushTimer?.cancel()
        flushTimer = nil
        flush()
    }

    public func append(ppg samples: [PPGSample], receivedAt: Date = Date()) {
        queue.async {
            let header = "received_at_unix,peripheral_timestamp_ms,adjusted_timestamp_ms,green,ir,red,clock_offset_ms\n"
            let rows = samples.map { sample in
                let adjusted = sample.timestampMs - self.clockOffsetMs
                return "\(receivedAt.timeIntervalSince1970),\(sample.timestampMs),\(adjusted),\(sample.green),\(sample.ir),\(sample.red),\(self.clockOffsetMs)\n"
            }
            self.buffer(named: "ppg.csv", header: header).append(rows)
        }
    }

    public func append(accel samples: [AccelSample], receivedAt: Date = Date()) {
        queue.async {
            let header = "received_at_unix,peripheral_timestamp_ms,adjusted_timestamp_ms,raw_x,raw_y,raw_z,x_mps2,y_mps2,z_mps2,clock_offset_ms\n"
            let conversionFactor = 9.81 / (16383.75 / 4.0)
            let rows = samples.map { sample in
                let adjusted = sample.timestampMs - self.clockOffsetMs
                let xMps2 = Double(sample.x) * conversionFactor
                let yMps2 = Double(sample.y) * conversionFactor
                let zMps2 = Double(sample.z) * conversionFactor
                return "\(receivedAt.timeIntervalSince1970),\(sample.timestampMs),\(adjusted),\(sample.x),\(sample.y),\(sample.z),\(xMps2),\(yMps2),\(zMps2),\(self.clockOffsetMs)\n"
            }
            self.buffer(named: "accel.csv", header: header).append(rows)
        }
    }

    public func append(eda samples: [EDASample], receivedAt: Date = Date()) {
        queue.async {
            let header = "received_at_unix,peripheral_timestamp_ms,adjusted_timestamp_ms,microsiemens,status,clock_offset_ms\n"
            let rows = samples.map { sample in
                let adjusted = sample.timestampMs - self.clockOffsetMs
                return "\(receivedAt.timeIntervalSince1970),\(sample.timestampMs),\(adjusted),\(sample.microsiemens),\(sample.status),\(self.clockOffsetMs)\n"
            }
            self.buffer(named: "eda.csv", header: header).append(rows)
        }
    }

    public func flush() {
        queue.async {
            try? FileManager.default.createDirectory(at: self.outputDirectory, withIntermediateDirectories: true)
            for buffer in self.buffers.values {
                buffer.flush()
            }
        }
    }

    private func buffer(named fileName: String, header: String) -> CSVBuffer {
        if let existing = buffers[fileName] {
            return existing
        }
        let newBuffer = CSVBuffer(fileURL: outputDirectory.appendingPathComponent(fileName), header: header)
        buffers[fileName] = newBuffer
        return newBuffer
    }
}

final class CSVBuffer {
    private let fileURL: URL
    private let header: String
    private var rows: [String] = []

    init(fileURL: URL, header: String) {
        self.fileURL = fileURL
        self.header = header
    }

    func append(_ newRows: [String]) {
        rows.append(contentsOf: newRows)
    }

    func flush() {
        guard !rows.isEmpty else { return }

        var content = ""
        if !FileManager.default.fileExists(atPath: fileURL.path) {
            content += header
        }
        content += rows.joined()

        do {
            if FileManager.default.fileExists(atPath: fileURL.path) {
                let handle = try FileHandle(forWritingTo: fileURL)
                defer { try? handle.close() }
                try handle.seekToEnd()
                try handle.write(contentsOf: Data(content.utf8))
            } else {
                try content.write(to: fileURL, atomically: true, encoding: .utf8)
            }
            rows.removeAll()
        } catch {
            // Keep rows in memory so the next flush can retry.
        }
    }
}

