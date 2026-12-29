# Deeli AI 0.16.0 • Android

The extracted directory is the project root. It includes both ARM architectures, a Gradle wrapper, the package com.deeli.ai (version code 28), the existing signing workflow and local Android library dependencies. It excludes downloaded models, APKs, local configuration and keys.

- See [PHONE.md](PHONE.md) for installation, permissions and field tests.
- See [REPORT.md](REPORT.md) for architecture, measurements, model sizes, limitations and the acceptance matrix.
- See [NOTICES.md](NOTICES.md) and [licenses/runtime.tsv](licenses/runtime.tsv) for third-party terms.
- The screenshot in verification is an Android JVM render using simulated services, not a capture from the owner's phone.

## Build

Use JDK 17, SDK 35 and Gradle 8.11.1. Initial dependency resolution requires Internet access. Run the following in this directory.

```sh
chmod +x gradlew
./gradlew testDebugUnitTest assembleRelease
```

The Android graphics tests need Robolectric SDK jars. They write app/build/evidence/home.png. For offline testing after caching Gradle dependencies and both Robolectric SDKs, pass -Drobolectric.dependency.dir=/absolute/path/to/jars and --offline.

## Upgrade with preserved data

Use the same private repository that holds your original signing secrets. Replace the prior project files with the contents of this ZIP, including .github. Check the diff for obsolete server and provider code. The workflow runs on push or manual dispatch and publishes to GitHub Releases. Check repository visibility before pushing. It expects the original KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD secrets. No values or signing material are included in this archive.

For production install the resulting release over the existing app. Local builds default to a test certificate. Compare signer fingerprints before installing an update. Do not uninstall the installed app or clear storage if signatures differ.
