# BuildLens 0.3.0 verification

Run sh tests/check.sh with JDK 17 or later. Expected result is 135 checks. The combined synthetic test checks 50 matches and the outcome on line 51. Tests also cover Devanagari advice, sensitive input exclusion, HTTP failures, cause selection, repeated messages, line order and size limits.

## Observed results

- [Java and Android build](https://github.com/thakorpravin01354-dot/BuildLens/actions/runs/50837869437) completed all 135 Java checks and verified APK packaging and signing.
- A phone test showed the sample and the HTTP 429 example, including related line numbers. The Hindi clipboard text matched the advice. The supplied UTF-8 report contained both findings and excluded all four raw lines of that example.
- [Android 15 emulator](https://github.com/thakorpravin01354-dot/BuildLens/actions/runs/50842671749) verified Hindi advice, successful build recognition, cancellation of Open file and Save report, rotation and Hindi preference after restart. Cancellation preserved the prior result. Storage side effects were not inspected. Earlier attempts encountered an emulator profile issue, a portrait-only display and a system launcher dialog. The successful run used the unchanged APK.
- [Release readback](https://github.com/thakorpravin01354-dot/BuildLens/actions/runs/50843703317) matched the original APK, checksum and certificate report byte for byte.

## Manual checks to reproduce

1. Launch the sample, switch Hindi on and tap Copy solution. Paste into an empty note. Only the Hindi advice should appear. Switch back to English.
2. Import tests/cause.txt. Expect a failed outcome with the HTTP 429 cause on line 3 and related resolution failure on line 2. Save a report and check it includes advice but no raw input or sample path.
3. Open tests/success.txt. Expect BUILD SUCCESSFUL on line 2 with no errors. Rotate and check the result.
4. Test cancellation of the file picker and report picker. No document should be saved on cancellation.

## How to interpret results

The analyzer gives priority to explicit Caused by lines, then indented Gradle causes beginning with a greater-than sign. Generic summaries have lower priority. A near match within 12 lines of the lead in the same group is labeled possibly related. These labels do not prove causation.

## Historical observations for v0.2.0

### Earlier host

Run `sh tests/check.sh` from the repository root with JDK 17 or a compatible newer JDK. The test script creates a temporary classes directory and deletes it on exit. Expected output is **PASS 31 host checks**. The preparation host used the JDK 21 compiler with source and target 17, which warned about the system modules path. This checks the analyzer separately from the Android activity.

Run `python3 tests/make_limits.py NEW_DIRECTORY` to create two synthetic UTF-8 files in a new directory. The second file adds exactly one byte. The two expected results below were also observed in a separate host run of the Java analyzer.

### Earlier Android observations

The following results were observed in screenshots supplied from one phone using synthetic input. The comparison uses the planned inputs and visible output. The screenshots do not establish an APK hash, an exact binary-to-source match, or a device compatibility matrix.

| Exercise | Observed result |
| --- | --- |
| Built-in sample | Missing launcher on line 2 |
| Combined inputs | All 15 categories displayed across the sample and two pasted examples |
| Repeated SDK error | One result for that category, with the first line retained |
| Successful build example | No match for that example |
| Empty input | Prompt to paste or choose Sample |
| Airplane mode | Two expected matches on lines 2 and 4 |
| 2,097,152-byte test | Preview and storage warning on the final line, 16,384 |
| 2,097,153-byte test | File exceeds 2 MiB |

For the last two checks use **Open file** with each generated file. Clear between trials. Read the status immediately after selection. Tapping **Analyze log** again can replace the import status.

An independent Android build was unavailable on the preparation host. The local Java checks do not compile Android resources or run the UI. Real-world accuracy, rotation during active import, accessibility at enlarged font sizes and other Android versions remain open for feedback.
