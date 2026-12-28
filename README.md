# Deeli AI 0.15.0 • Offline edition

Android 8+ • ARM • com.deeli.ai • version code 27

Start with [Phone setup and acceptance](PHONE.md). See [Engineering report](REPORT.md) for measured results, estimates and remaining gaps. The included test APK uses a local Android debug certificate. **Do not uninstall an existing Deeli installation to resolve a signature mismatch.** For an in-place upgrade, use the APK produced by your original GitHub Actions signing workflow.

## Source-only ZIP

This folder is the project root. The app targets arm64-v8a and armeabi-v7a. The bundled sherpa AAR omits unused Intel libraries. No APK, model packs or signing keys are included. Download packs in Models or import from the separate master archive. Verification records describe the original build.

## Rebuild or update

Copy the **contents** of this ZIP, including .github, into the existing repository root. Remove stale source files and the old server directory from that checkout before building. Keep the existing repository signing secrets private. The push workflow publishes a release, so use a separate local checkout for experiments.

Use JDK 17, Android SDK 35 and Gradle 8.11.1. Initial Gradle dependency resolution needs a connection. From the project directory run `gradle wrapper --gradle-version 8.11.1` if needed, then `./gradlew testDebugUnitTest assembleRelease`. Local builds without signing environment variables fall back to a debug certificate. The Actions workflow decodes the repository keystore and supplies the original signing variables. No signing key is shipped. Do not commit a keystore.

The app starts with local commands, even without packs. Weather requires tapping its online tile. Voice packs are for personal noncommercial use. Review [notices](NOTICES.md) before redistribution.
