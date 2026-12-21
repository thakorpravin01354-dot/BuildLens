# BuildLens 0.3.0 · Development

Analyze Android build logs on your phone. The analyzer works offline, groups duplicate messages and shows a likely cause when it finds one. Android 8.0 or newer.

## New in this branch

- 50 English detection rules covering dependency downloads, toolchains, Android resources, signing and installation.
- A suggested starting line, issue levels and nearby messages that may be related. These are heuristics. A single category can hide later occurrences.
- Switch between English and Hindi advice. Titles and the rest of the interface remain in English. Tap **Copy solution** to copy only the selected advice.
- **Save report** opens Android’s document picker. The UTF-8 text report contains categories, line numbers and advice. It excludes raw log lines, paths and project names. The chosen document provider controls where the report is stored.
- Explicit Gradle success and failure summaries. Multiple summaries request separate logs. No matching rule alone does not mean a build succeeded.

## Builds and signing

For a development build open this project root in AndroidIDE and select Assemble Debug. The debug ID ends in .debug. For the separate CI smoke test use only BuildLens-0.3.0-test.apk. Its ID ends in .test030 and its signing key lasts one run. Reinstalling a different test build may require removing the previous test app. The unsigned APK cannot be installed directly. See [local signing](docs/SIGNING.md) for a permanent identity.

The [earlier v0.2.0 preview](https://github.com/thakorpravin01354-dot/BuildLens/releases/tag/v0.2.0) is a separate download with 15 categories. These screenshots show that previous version.

<table>
<tr>
<td width="33%"><img src="docs/screenshots/sample.webp" alt="The sample identifies a missing Gradle launcher on line 2."></td>
<td width="33%"><img src="docs/screenshots/offline.webp" alt="Two results from three error lines with airplane mode enabled."></td>
<td width="33%"><img src="docs/screenshots/large-file.webp" alt="The large log preview and a storage error on line 16384."></td>
</tr>
<tr><td>Find the first match</td><td>Skip repeated errors</td><td>Scan beyond the preview</td></tr>
</table>

## Try it

1. Launch the app. The built-in sample should show **Gradle launcher missing** on line 2.
2. Tap **Clear**, long-press the text field, paste one failed build and tap **Analyze log**.
3. Alternatively, tap **Open file** and select [multiple.txt](tests/multiple.txt) from the extracted project. BuildLens analyzes it automatically. The repeated SDK warning counts once, so the results are on lines 2 and 4.
4. Tap Copy solution for the advice. Use **Clear** before switching logs.

An error such as `bash: ./gradlew: No such file or directory` suggests checking the project root and wrapper files. An exit code alone can have several causes, so BuildLens leaves an isolated `exit code 127` unmatched.

## What it detects

The [50 examples](tests/cases.tsv) cover the Gradle launcher and wrapper, network errors, HTTP rate limits and offline dependencies, SDK paths and platforms, Java and Gradle versions, memory and storage, manifest merging, duplicate classes, resource linking and unresolved code references.

Rules match English text in log order. Only the first match per category appears. A highlighted line is a clue. It might be a quoted message, an earlier failure, or a symptom of another error. A log with no matches can still contain a failed build.

| Input | Behavior |
| --- | --- |
| Pasted text | Up to 32,768 UTF-16 code units |
| Local file | UTF-8 up to 2 MiB (2,097,152 bytes) |
| Large input file | Read-only preview of the first 500 UTF-16 code units. The analyzer scans beyond the preview. |
| Oversized file | Rejected. The old text can remain visible. Check the status before pressing Analyze again. |

## Build from source

Open the directory containing `settings.gradle` and `gradlew` in AndroidIDE or Android Studio. Use JDK 17, SDK platform 35, Build Tools 35.0.0, Android Gradle Plugin 8.9.2 and the included Gradle 8.11.1 wrapper. The initial build needs access to dependencies or a prepared cache.

On Linux or macOS run the following from the project root.

```sh
chmod +x gradlew
./gradlew :app:assembleDebug
```

On Windows run `gradlew.bat :app:assembleDebug`. In AndroidIDE select **Assemble Debug**. The expected debug output is `app/build/outputs/apk/debug/app-debug.apk`. This source package contains no APK or signing keys.

## Privacy and verification

The app analyzes logs in memory. Its manifest requests no permissions. The system picker opens the file you choose. Clipboard and keyboard behavior depend on Android and your settings. Clear sensitive input and use synthetic examples in bug reports.

Run `sh tests/check.sh` with a JDK for the Java checks. See [test evidence](docs/TESTING.md), [release notes](CHANGELOG.md) and [contributing](CONTRIBUTING.md).

## License

Original BuildLens code is available under the [MIT license](LICENSE). The included Gradle wrapper and launch scripts retain their upstream notices and [Apache 2.0 license](LICENSE-Gradle.txt).
