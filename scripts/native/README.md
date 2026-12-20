# Native resources

These scripts prepare the bundled prediction libraries for Windows x64, Linux x64 and arm64, macOS on Intel or Apple Silicon, and Android arm64 (Java launchers such as Zalith or Pojav). The Android library is cross-compiled with the NDK on any host: `ANDROID_NDK_HOME=<ndk> bash build-native.sh android-aarch64`. The CI workflow checks and packages each platform's library. Players do not need to compile or install the engine separately.

See the [project README](../../README.md) for installation and usage.
