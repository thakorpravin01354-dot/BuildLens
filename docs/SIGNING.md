# Sign on your own device

The public workflow has no release signing key. Use a private terminal on your trusted machine with Bash, keytool, sha256sum and Android SDK Build Tools 35.0.0. Set ANDROID_HOME to your SDK root. Keep HOME in private storage outside the project.

If you already distribute dev.buildlens.offline, continue with your original key. Do not replace it. Before the first distribution only, run the following command and enter a strong password directly at the interactive prompt.

    bash tools/sign-release.sh init

The script creates ~/.buildlens-signing/BuildLens.p12 with alias buildlens. Securely back up the key and the password separately outside the project. Never upload the keystore or password to GitHub, issues or chat.

Build the unsigned APK using the Gradle release task or tools/sdk-build.sh. From the project root run

    bash tools/sign-release.sh BuildLens-0.3.0-unsigned.apk

For Gradle use app/build/outputs/apk/release/app-release-unsigned.apk as the input instead. This script checks version and manifest, aligns the file and prompts for the private password. It verifies the result and prints certificate and APK digests. Record the certificate SHA-256 fingerprint for comparison before future releases. Keep the same signing identity and increase versionCode on every update.

The original locally built 0.2.0 debug app may have the same package name with a different signature. Export anything needed before deciding whether to remove it. Test and preview packages use separate IDs.
