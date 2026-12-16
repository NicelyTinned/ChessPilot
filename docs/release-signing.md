# Signed Android releases

ChessPilot uses one GitHub Environment secret for upload signing:

- Environment: `android-release`
- Secret: `ANDROID_SIGNING_BUNDLE`
- Value: JSON containing `keystoreBase64` and `password`.

The key alias is `chesspilot-upload`. The PKCS#12 store password and key password are the same. GitHub's automatically provided `GITHUB_TOKEN` publishes releases, so no personal access token is needed.

## 1. Generate the key once with GitHub Actions

1. Open **Actions → Generate Android Signing Key**.
2. Select **Run workflow** on the default branch.
3. Wait for the workflow to finish, then download the `chesspilot-android-signing-key` artifact.
4. Extract it locally. It contains:
   - `chesspilot-upload-key.p12`: the durable private-key backup. Store it securely offline.
   - `ANDROID_SIGNING_BUNDLE.json`: the JSON value to use as the GitHub Environment secret.
5. After confirming both files downloaded and the keystore backup is stored securely, delete the `chesspilot-android-signing-key` artifact from the workflow run. It also expires automatically after one day.
6. Open **Settings → Environments** and create an environment named `android-release`.
7. Inside that environment, add an environment secret named `ANDROID_SIGNING_BUNDLE`. Paste the complete contents of `ANDROID_SIGNING_BUNDLE.json` as its value.
8. Securely delete the downloaded JSON bundle after saving the secret. Keep the `.p12` backup in secure storage. Never commit either file.

The one-time workflow requires no pre-existing secrets and does not print the password or private key in its logs. Treat the artifact and downloaded bundle as highly sensitive while they exist. Anyone who can download the artifact can obtain the app's upload key, so keep repository access restricted and delete the artifact promptly.

## 2. Build and publish a release

Push a semantic version tag:

```bash
git tag v0.6.1
git push origin v0.6.1
```

The Android Build workflow runs tests, builds a signed APK and Android App Bundle (AAB), verifies both signatures, calculates SHA-256 checksums, and publishes the files to a GitHub Release. Re-running the same tag replaces the uploaded assets.

Tags must use `vMAJOR.MINOR.PATCH`. The workflow sets `versionName` from the tag and computes `versionCode` as `MAJOR × 1,000,000 + MINOR × 1,000 + PATCH`; minor and patch components must be below 1000. This gives ordinary release sequences monotonically increasing Android version codes.

Branch pushes, pull requests, and manual runs that are not version tags continue to build an unsigned debug APK. Release signing material is loaded only for version-tag builds, stored under the ephemeral runner's temporary directory, and is not uploaded as a release artifact.

## Security notes

- Back up `chesspilot-upload-key.p12` securely. The environment secret is not a backup. Losing the upload key can disrupt future updates unless the app-signing provider supports an upload-key reset.
- Protect the GitHub account and repository permissions, because repository administrators can change workflows that access secrets.
- Consider restricting the `android-release` environment to version tags and enabling required reviewers if your GitHub plan and release process support it. The build job references this environment, so configure its deployment rules carefully.
- Prefer Android Play App Signing for Play distribution; this is the upload key, not necessarily the key Google uses to sign APKs delivered to users.
- A signed build passing CI is not a substitute for testing installation, upgrade paths, permissions, and behavior on real devices.
