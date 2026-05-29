// swift-tools-version: 5.9

import PackageDescription

let package = Package(
    name: "SensorBridgeReceiver",
    platforms: [
        .iOS(.v15),
        .macOS(.v12)
    ],
    products: [
        .library(
            name: "SensorBridgeReceiver",
            targets: ["SensorBridgeReceiver"]
        )
    ],
    targets: [
        .target(
            name: "SensorBridgeReceiver",
            path: "SensorBridgeReceiver"
        ),
        .testTarget(
            name: "SensorBridgeReceiverTests",
            dependencies: ["SensorBridgeReceiver"],
            path: "Tests"
        )
    ]
)

