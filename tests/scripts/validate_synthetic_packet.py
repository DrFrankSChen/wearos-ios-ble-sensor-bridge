#!/usr/bin/env python3
import pathlib
import struct
import sys


def read_hex_packet(path: pathlib.Path) -> bytes:
    chunks = []
    for line in path.read_text().splitlines():
        stripped = line.strip()
        if not stripped or stripped.startswith("#"):
            continue
        chunks.append(stripped)
    return bytes.fromhex("".join(chunks))


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: validate_synthetic_packet.py samples/synthetic_packet.hex", file=sys.stderr)
        return 2

    packet = read_hex_packet(pathlib.Path(sys.argv[1]))
    expected_size = 8 + 25 * 4 * 3
    if len(packet) != expected_size:
        print(f"invalid packet size: {len(packet)} bytes, expected {expected_size}", file=sys.stderr)
        return 1

    timestamp_ms = struct.unpack_from("<Q", packet, 0)[0]
    offset = 8
    green = list(struct.unpack_from("<25i", packet, offset))
    offset += 25 * 4
    ir = list(struct.unpack_from("<25i", packet, offset))
    offset += 25 * 4
    red = list(struct.unpack_from("<25i", packet, offset))

    print(f"timestamp_ms={timestamp_ms}")
    print(f"sample_count={len(green)}")
    print(f"first_sample={timestamp_ms},{green[0]},{ir[0]},{red[0]}")
    print(f"last_sample={timestamp_ms + 24 * 40},{green[-1]},{ir[-1]},{red[-1]}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
