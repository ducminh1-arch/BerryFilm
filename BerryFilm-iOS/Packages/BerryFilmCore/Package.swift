// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "BerryFilmCore",
    platforms: [
        .iOS(.v15),
        .macOS(.v12)
    ],
    products: [
        .library(
            name: "BerryFilmCore",
            targets: ["BerryFilmCore"]
        )
    ],
    targets: [
        .target(
            name: "BerryFilmCore",
            dependencies: []
        ),
        .testTarget(
            name: "BerryFilmCoreTests",
            dependencies: ["BerryFilmCore"]
        )
    ]
)
