# BuildLens · Android build log analyzer

Find the line to check first in an AndroidIDE or Gradle build log. BuildLens works offline on Android 8.0 or later, with 50 detection categories and advice in English and Hindi.

**[Download BuildLens v0.3.0 for Android](https://github.com/thakorpravin01354-dot/BuildLens/releases/download/v0.3.0/BuildLens-0.3.0-test.apk)** · [Preview notes](https://github.com/thakorpravin01354-dot/BuildLens/releases/tag/v0.3.0) · [Verify the download](https://github.com/thakorpravin01354-dot/BuildLens/releases/download/v0.3.0/SHA256SUMS.txt) · [Share feedback](https://github.com/thakorpravin01354-dot/BuildLens/issues/new?template=preview.md)

This preview installs separately from [v0.2.0](https://github.com/thakorpravin01354-dot/BuildLens/releases/tag/v0.2.0). Its package is `dev.buildlens.offline.test030`. It uses a one-time signing key, so a future build signed with another key cannot update it in place. If you already installed this v0.3.0 test APK, you have the published build.

<table>
<tr><td width="50%"><img src="docs/screenshots/hindi-030.png" alt="BuildLens highlights the missing Gradle launcher and gives Hindi advice."></td>
<td width="50%"><img src="docs/screenshots/success-030.png" alt="BuildLens recognizes a successful build on line two and reports no matches."></td></tr>
<tr><td>Hindi advice and one-tap copying</td><td>Successful build with zero matches</td></tr>
</table>

## Try it in a minute

1. Open the sample. The missing Gradle launcher appears on line 2.
2. Tap **Clear**, paste the following log and tap **Analyze log**.

```text
Starting build
Could not resolve all files for configuration demo
Caused by: HTTP 429 Too Many Requests
BUILD FAILED in 5s
```

BuildLens suggests checking the rate limit on line 3 and marks line 2 as possibly related. The failure summary is on line 4.

Switch on **Hindi advice** to change the suggestions. **Copy solution** copies the selected advice. **Save report** writes the categories, line numbers and suggested steps to a UTF-8 file using the system picker. It omits raw log lines. Choose a local folder if you want the file to stay on your device.

You can also tap **Open file** and choose [multiple.txt](tests/multiple.txt) from the source archive. The duplicate SDK message counts once.

## What it detects

The [50 examples](tests/cases.tsv) cover the Gradle launcher and wrapper, network errors, HTTP rate limits and offline dependencies, SDK paths and platforms, Java and Gradle versions, memory and storage, manifest merging, duplicate classes, resource linking and unresolved code references.

Rules match English text in log order. Only the first match per category appears. A highlighted line is a clue. It might be a quoted message, an earlier failure, or a symptom of another error. A log with no matches can still contain a failed build.

| Input | Behavior |
| --- | --- |
| Pasted text | Up to 32,768 UTF-16 code units |
| Local file | UTF-8 up to 2 MiB (2,097,152 bytes) |
| Large input file | Read-only preview of the first 500 UTF-16 code units. The analyzer scans beyond the preview. |
| Oversized file | Rejected. The old text can remain visible. Check the status before pressing Analyze again. |

## Verified preview

[135 Java checks](https://github.com/thakorpravin01354-dot/BuildLens/actions/runs/50837869437) passed. [Six Android 15 emulator checks](https://github.com/thakorpravin01354-dot/BuildLens/actions/runs/50842671749) covered Hindi advice, successful builds, picker cancellation, rotation and preference retention. The [publication workflow](https://github.com/thakorpravin01354-dot/BuildLens/actions/runs/50843703317) downloaded and compared the published files with the tested artifacts.

## Build from source

Open the directory containing `settings.gradle` and `gradlew` in AndroidIDE or Android Studio. Use JDK 17, SDK platform 35, Build Tools 35.0.0, Android Gradle Plugin 8.9.2 and the included Gradle 8.11.1 wrapper. The initial build needs access to dependencies or a prepared cache.

On Linux or macOS run the following from the project root.

```sh
chmod +x gradlew
./gradlew :app:assembleDebug
```

On Windows run `gradlew.bat :app:assembleDebug`. In AndroidIDE select **Assemble Debug**. The expected debug output is `app/build/outputs/apk/debug/app-debug.apk`. The debug package ends in .debug. The published test package was built separately with [Android SDK tools](tools/sdk-build.sh). See [local signing](docs/SIGNING.md) for builds you maintain yourself.

## Privacy and verification

The app analyzes logs in memory. Its manifest requests no permissions. The system picker opens the file you choose. Clipboard and keyboard behavior depend on Android and your settings. Clear sensitive input and use synthetic examples in bug reports.

Run `sh tests/check.sh` with a JDK for the Java checks. See [test evidence](docs/TESTING.md), [release notes](CHANGELOG.md) and [contributing](CONTRIBUTING.md).

## License

Original BuildLens code is available under the [MIT license](LICENSE). The included Gradle wrapper and launch scripts retain their upstream notices and [Apache 2.0 license](LICENSE-Gradle.txt).
