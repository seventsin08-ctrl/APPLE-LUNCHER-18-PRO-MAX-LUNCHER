# Performance validation

- Debug APK built successfully with Gradle 8.11.1 and Android SDK 35.
- APK size: approximately 26 MB (debug, includes Compose runtime and native libraries).
- Android lint: no issues found.
- No emulator or Android device was attached, and `/dev/kvm` is unavailable. Startup latency, memory use, scrolling frame pacing, battery draw, and low-memory recovery were therefore not measured. No performance claims are made for those areas.
