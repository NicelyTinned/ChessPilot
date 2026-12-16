# ChessPilot (Phase 1 – foundation)

Status: **source written, NOT yet compiled or run.** The authoring environment had no Android SDK/Gradle.

## Build
1. Install Android Studio (current stable) with JDK 17+ and Android SDK Platform 35.
2. File > Open > this folder. Studio generates the Gradle wrapper and syncs.
   (CLI alternative: install Gradle 8.9+, run `gradle wrapper`, then `./gradlew assembleDebug`.)
3. Unit tests: `./gradlew testDebugUnitTest`
4. Run on a device/emulator (API 26+).

If sync fails on versions, bump the entries in `gradle/libs.versions.toml` (AGP must match the Gradle version).
See docs/architecture.md for design and the checklist.

## GitHub Actions

Two workflows are included:

- **Android Build** (`.github/workflows/android-build.yml`) runs unit tests, builds the debug APK, and uploads it as the `chesspilot-debug-apk` artifact. It runs on pushes to `main`/`master`, pull requests, and manual dispatch.
- **Generate Android Signing Key** (`.github/workflows/generate-signing-key.yml`) is a manual workflow that creates a JKS upload keystore and uploads it with its credentials as the `chesspilot-signing-material` artifact.

### Generate a signing key

1. Push this project to a **private GitHub repository**.
2. Open **Actions → Generate Android Signing Key → Run workflow**.
3. Download the `chesspilot-signing-material` artifact from that run.
4. Store the `.jks` keystore and credentials in a secure password manager or other secure backup.
5. Delete the downloaded copy when safely backed up, and delete the GitHub artifact/run when no longer needed.

**Security:** the signing artifact contains a private key and its passwords. Anyone who obtains it can sign an app update using that key. Run this workflow only in a private repository with trusted collaborators, restrict Actions access, and never commit the artifact or credentials. The artifact expires after one day, but manually delete it sooner once backed up. Keep at least one secure backup: losing the key can prevent updates signed with that key from being accepted.

The build workflow intentionally builds an unsigned **debug** APK and needs no repository secrets or custom environment variables. It installs Android Platform 35 and Build Tools 34.0.0 explicitly, matching `compileSdk = 35` and Android Gradle Plugin 8.7.3. The project uses Gradle 8.9 and JDK 17; AGP 8.7 requires Gradle 8.9 and JDK 17. The generated key is prepared for a later signed-release workflow; it is not automatically connected to the current Gradle release build.

The project currently does not include the Gradle Wrapper (`gradlew`). GitHub Actions therefore provisions Gradle 8.9 directly and invokes `gradle`. Adding and committing the Gradle Wrapper is recommended before distributing the project to other developers.
