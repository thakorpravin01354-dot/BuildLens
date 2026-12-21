package dev.buildlens.offline;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

public final class Analyzer {
    public static final int LIMIT = 2 * 1024 * 1024;
    public static final String SAMPLE = "Starting build…\nbash: ./gradlew: No such file or directory\nProcess finished with exit code 127";
    private static final Pattern ANSI = Pattern.compile("\\x1b\\[[0-9;]*m");
    private static final class Rule {
        final Pattern pattern;
        final String title, advice, hindi, group;
        Rule(String regex, String title, String advice, String hindi, String group) {
            this.hindi = hindi;
            this.group = group;
            pattern = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
            this.title = title;
            this.advice = advice;
        }
    }
    private static final Rule[] RULES = {
        new Rule("gradlew(?:\\.bat)?[^\\n]{0,60}(?:no such file|not found|is not recognized)", "Gradle launcher missing",
            "Open the folder containing settings.gradle or settings.gradle.kts. Check for gradlew and gradle/wrapper. Restore missing files from the same trusted project revision. If gradlew exists, check its line endings and shell path.",
            "प्रोजेक्ट का मुख्य फ़ोल्डर खोलें और gradlew व gradle/wrapper की फ़ाइलें जाँचें।", "build"),
        new Rule("gradlew.{0,20}permission denied|permission denied.{0,20}gradlew", "Launcher permission denied",
            "Check that the project is in executable storage. For a trusted wrapper on a Unix filesystem, run chmod +x gradlew in the project root.",
            "भरोसेमंद gradlew को चलाने की अनुमति और फ़ोल्डर की पहुँच जाँचें।", "build"),
        new Rule("org\\.gradle\\.wrapper\\.GradleWrapperMain|gradle-wrapper\\.jar.{0,30}(missing|not found)", "Wrapper class unavailable",
            "Check gradle/wrapper/gradle-wrapper.jar and the launcher classpath. Restore the matching wrapper set from version control.",
            "मूल प्रोजेक्ट से सही gradle-wrapper.jar बहाल करें।", "build"),
        new Rule("network is unreachable|unknownhostexception|could not resolve host|name or service not known", "Network or DNS unavailable",
            "Check the failing host and network access. A wrapper download needs a cached distribution or network access even when Gradle tasks use offline mode.",
            "सर्वर का पता, इंटरनेट और DNS सेटिंग जाँचें।", "repo"),
        new Rule("\\b(?:received status code 429 from server|http(?:/[0-9.]{1,8})?[ \\t]+429[ \\t]+too many requests)\\b", "Too many requests (HTTP 429)",
            "The server is limiting requests. Pause retries and follow any Retry-After delay. For dependency downloads, reuse the Gradle cache and check for parallel builds fetching the same files.",
            "सर्वर अनुरोध सीमित कर रहा है। Retry-After का समय बीतने दें और कैश का उपयोग करें।", "repo"),
        new Rule("no cached version .{0,512}offline mode|no cached resource .{0,512}offline mode", "Dependency missing offline",
            "Check which dependency and version the log names. Populate the cache from the configured trusted repository before retrying offline.",
            "ऑफ़लाइन बिल्ड से पहले ज़रूरी लाइब्रेरी को कैश में डाउनलोड करें।", "repo"),
        new Rule("sdk location not found|android_home is not set", "Android SDK path missing",
            "Check the SDK path in the IDE and sdk.dir in local.properties. Use the installed SDK directory on this device.",
            "IDE की SDK सेटिंग और local.properties में sdk.dir जाँचें।", "sdk"),
        new Rule("failed to find target with hash string|platforms;android-\\d+.{0,512}(?:missing|not installed)|failed to find platform sdk", "Android platform unavailable",
            "Check compileSdk and the SDK folder. Install the requested platform using the SDK manager for this host.",
            "compileSdk के अनुसार सही Android प्लेटफ़ॉर्म लगाएँ।", "sdk"),
        new Rule("android gradle plugin requires java|requires jvm runtime version|invalid source release|invalid target release|unsupported class file major version", "Java compatibility issue",
            "Compare the JVM shown by ./gradlew --version with the build plugin requirements and Java toolchain. The IDE may use a different JDK from your terminal.",
            "IDE और टर्मिनल की JDK सेटिंग को प्लगइन की ज़रूरत से मिलाएँ।", "java"),
        new Rule("minimum supported gradle version|requires gradle version", "Gradle version mismatch",
            "Compare the required version in the log with distributionUrl in gradle/wrapper/gradle-wrapper.properties. Use a wrapper compatible with your plugin.",
            "प्लगइन की ज़रूरत के अनुसार Gradle wrapper संस्करण जाँचें।", "build"),
        new Rule("outofmemoryerror|java heap space|gc overhead limit exceeded", "Build ran out of memory",
            "Identify the failing process. Close unused apps and reduce concurrent Gradle workers before increasing heap limits on a phone.",
            "मेमोरी कम है। अन्य ऐप बंद करें और एक साथ चलने वाले वर्कर घटाएँ।", "host"),
        new Rule("no space left on device|insufficient disk space", "Storage exhausted",
            "Check space on both the project and cache volumes. Back up source files before removing generated outputs.",
            "प्रोजेक्ट और कैश की खाली जगह जाँचें। फ़ाइलें हटाने से पहले बैकअप लें।", "host"),
        new Rule("manifest merger failed|uses-sdk:minSdkVersion .{0,512}cannot be smaller", "Manifest merge conflict",
            "Read the merger report for the conflicting library or attribute. Compare minimum SDK requirements before changing device support.",
            "मैनिफ़ेस्ट मर्ज रिपोर्ट में लाइब्रेरी की शर्तें और न्यूनतम SDK देखें।", "resources"),
        new Rule("duplicate class .{0,512}found in|program type already present", "Duplicate classes",
            "Find both modules named in the error. Inspect the dependency tree and align versions before excluding a dependency.",
            "दोनों मॉड्यूल में एक ही क्लास है। लाइब्रेरी के संस्करण मिलाएँ।", "code"),
        new Rule("android resource linking failed|aapt2?.{0,512}error:|error: resource .{0,512}not found", "Resource linking failed",
            "Start at the first file and line reported by AAPT. Check resource names, XML references and the selected build variant.",
            "पहली AAPT त्रुटि में फ़ाइल, लाइन और संसाधन का नाम जाँचें।", "resources"),
        new Rule("cannot find symbol|unresolved reference", "Missing code reference",
            "Check the first reported symbol, its import, module dependencies and generated sources for this variant.",
            "बताए गए नाम, इम्पोर्ट और मॉड्यूल की लाइब्रेरी जाँचें।", "code"),
        new Rule("received status code 401 from server|http 401 unauthorized", "Repository login required",
            "Check the configured credentials and token expiry. Keep tokens out of logs.",
            "रिपॉज़िटरी के लॉगिन और टोकन की अवधि जाँचें। टोकन लॉग में न डालें।", "repo"),
        new Rule("received status code 403 from server|http 403 forbidden", "Repository access denied",
            "Confirm your account can read the requested package and repository.",
            "खाते को इस पैकेज और रिपॉज़िटरी को पढ़ने की अनुमति है या नहीं, जाँचें।", "repo"),
        new Rule("received status code 404 from server|http 404 not found", "Artifact URL missing",
            "Check the repository address, artifact name and published version.",
            "रिपॉज़िटरी का पता, पैकेज का नाम और प्रकाशित संस्करण जाँचें।", "repo"),
        new Rule("received status code 5\\d\\d from server|http 503 service unavailable", "Repository service error",
            "Check the service status before retrying the same dependency request.",
            "दोबारा डाउनलोड करने से पहले सर्वर की स्थिति जाँचें।", "repo"),
        new Rule("read timed out|connect timed out|sockettimeoutexception", "Download timed out",
            "Check connectivity and proxy settings for the named host.",
            "संबंधित सर्वर का कनेक्शन और प्रॉक्सी सेटिंग जाँचें।", "repo"),
        new Rule("pkix path building failed|unable to find valid certification path", "Certificate chain rejected",
            "Check the system clock and JDK trust store. Keep TLS checks enabled.",
            "घड़ी और JDK के भरोसेमंद प्रमाणपत्र जाँचें। TLS जाँच चालू रखें।", "repo"),
        new Rule("connection refused|connectexception: failed to connect", "Connection refused",
            "Verify the service address, port and configured proxy.",
            "सर्वर का पता, पोर्ट और प्रॉक्सी जाँचें।", "repo"),
        new Rule("could not resolve all files for configuration|could not resolve all artifacts for configuration", "Dependency resolution failed",
            "Read the nested error for the exact repository or artifact failure.",
            "नीचे दिए गए कारण में पैकेज या सर्वर की असली त्रुटि देखें।", "repo"),
        new Rule("could not find [\\w.-]+:[\\w.-]+:[\\w.-]+", "Dependency version missing",
            "Verify the group, module, version and configured repositories.",
            "ग्रुप, मॉड्यूल, संस्करण और रिपॉज़िटरी की सूची जाँचें।", "repo"),
        new Rule("plugin \\[id: .{1,220}was not found", "Plugin missing",
            "Check the plugin ID, version and pluginManagement repositories.",
            "प्लगइन की आईडी, संस्करण और pluginManagement की सूची जाँचें।", "repo"),
        new Rule("licenses? (?:have |has )?not been accepted|licenses? for .{1,180}not accepted", "SDK license pending",
            "Review the required licenses in the SDK manager for the active SDK.",
            "इस्तेमाल हो रहे SDK के मैनेजर में ज़रूरी लाइसेंस पढ़ें।", "sdk"),
        new Rule("failed to find build tools revision|installed build tools revision .{1,60}corrupted", "Build Tools missing or damaged",
            "Check the requested revision in SDK Manager and repair that package.",
            "SDK मैनेजर में माँगा गया Build Tools संस्करण जाँचें और पैकेज ठीक करें।", "sdk"),
        new Rule("ndk .{0,200}did not have a source.properties file|ndk not configured", "NDK installation incomplete",
            "Check ndkVersion and the matching side-by-side SDK package.",
            "ndkVersion के अनुसार सही NDK पैकेज लगाएँ।", "sdk"),
        new Rule("cmake .{0,160}was not found|could not find cmake", "CMake unavailable",
            "Match the CMake version in the external native build configuration.",
            "नेटिव बिल्ड में दिए CMake संस्करण को जाँचें।", "sdk"),
        new Rule("java_home is set to an invalid directory|java_home is not set", "JAVA_HOME misconfigured",
            "Point JAVA_HOME to a JDK directory containing bin/java.",
            "JAVA_HOME में उस JDK का फ़ोल्डर दें जिसमें bin/java है।", "java"),
        new Rule("inconsistent jvm.target compatibility|jvm target compatibility should be set to the same", "Java and Kotlin targets differ",
            "Set matching Java and Kotlin bytecode targets in the affected module.",
            "इस मॉड्यूल में Java और Kotlin का JVM लक्ष्य एक जैसा रखें।", "java"),
        new Rule("compiled with an incompatible version of kotlin", "Kotlin metadata incompatible",
            "Check the dependency metadata version against the Kotlin compiler.",
            "लाइब्रेरी का मेटाडेटा और Kotlin कंपाइलर संस्करण मिलाएँ।", "java"),
        new Rule("namespace not specified", "Android namespace missing",
            "Set the module namespace inside its android block.",
            "मॉड्यूल के android ब्लॉक में namespace तय करें।", "build"),
        new Rule("could not find method .{1,160} for arguments", "Unknown Gradle method",
            "Check the plugin, DSL syntax and block where the method is called.",
            "प्लगइन, DSL और मेथड वाले ब्लॉक की जाँच करें।", "build"),
        new Rule("could not get unknown property", "Unknown Gradle property",
            "Check the property name and whether it is defined before use.",
            "प्रॉपर्टी का नाम और उपयोग से पहले उसकी परिभाषा जाँचें।", "build"),
        new Rule("task .{1,140} not found in (?:root |project)|cannot locate tasks that match", "Gradle task missing",
            "List the module tasks and check the selected variant.",
            "मॉड्यूल की टास्क सूची में चुना हुआ वेरिएंट जाँचें।", "build"),
        new Rule("timeout waiting to lock|could not lock .{1,160}cache", "Gradle cache locked",
            "Check for another running build. Wait for it to finish before retrying.",
            "दूसरा बिल्ड चल रहा हो तो पूरा होने दें, फिर प्रयास करें।", "host"),
        new Rule("gradle build daemon disappeared|daemon has disappeared", "Gradle daemon stopped",
            "Check the daemon log and available memory around the failure.",
            "त्रुटि के समय का डेमन लॉग और उपलब्ध मेमोरी देखें।", "host"),
        new Rule("unable to create native thread", "Thread limit reached",
            "Reduce worker concurrency and check process limits.",
            "एक साथ चलने वाले वर्कर घटाएँ और प्रोसेस सीमा जाँचें।", "host"),
        new Rule("android:exported needs to be explicitly specified", "Component visibility missing",
            "Declare exported explicitly for the named component. Limit access to its intended callers.",
            "दिए गए कंपोनेंट के लिए exported तय करें। पहुँच ज़रूरत तक सीमित रखें।", "resources"),
        new Rule("duplicate resources|resource .{1,150} already defined", "Resource defined twice",
            "Compare the two definitions in the same resource configuration.",
            "एक ही कॉन्फ़िगरेशन में संसाधन की दोनों परिभाषाएँ जाँचें।", "resources"),
        new Rule("xmlpullparserexception|xml document structures must start and end|not well-formed \\(invalid token\\)", "Malformed XML",
            "Check the indicated tag, closing delimiter and escaped characters.",
            "बताए गए टैग, समापन चिह्न और विशेष अक्षर जाँचें।", "resources"),
        new Rule("missing classes detected while running r8|r8: missing class", "R8 missing classes",
            "Check runtime dependencies and review the generated missing rules individually.",
            "रनटाइम लाइब्रेरी और R8 के सुझाए नियम एक-एक करके जाँचें।", "code"),
        new Rule("cannot fit requested classes in a single dex|too many method references", "DEX reference limit",
            "Inspect dependency size and multidex configuration for the minimum SDK.",
            "लाइब्रेरी का आकार और न्यूनतम SDK की multidex सेटिंग जाँचें।", "code"),
        new Rule("keystore file .{1,250} not found for signing config", "Signing file missing",
            "Check the private file path and restore the original key from a secure backup.",
            "निजी कीस्टोर का पता जाँचें और बैकअप से मूल कुंजी बहाल करें।", "sign"),
        new Rule("keystore password was incorrect|cannot recover key", "Signing credentials rejected",
            "Check the alias and password locally. Never include them in a report.",
            "उपनाम और पासवर्ड अपने डिवाइस पर जाँचें। रिपोर्ट में शामिल न करें।", "sign"),
        new Rule("install_failed_update_incompatible", "Installed signature differs",
            "Verify the installed package and original signing key before updating.",
            "अपडेट से पहले इंस्टॉल किए ऐप और मूल हस्ताक्षर कुंजी की जाँच करें।", "install"),
        new Rule("install_failed_version_downgrade", "Older version blocked",
            "Compare versionCode with the installed build and use a newer version.",
            "इंस्टॉल किए ऐप का versionCode जाँचें और नया संस्करण चुनें।", "install"),
        new Rule("install_failed_no_matching_abis", "Native architecture mismatch",
            "Choose an APK containing native libraries for this device ABI.",
            "इस फ़ोन के ABI वाली नेटिव लाइब्रेरी का APK चुनें।", "install"),
    };
    public static final class Hit {
        public final int line;
        public final String title, advice, evidence, hindi, group;
        final int score;
        public final boolean warning;
        public String solution(boolean hi) { return hi ? hindi : advice; }
        Hit(int line, Rule rule, String text, int position) {
            this.line = line;
            title = rule.title;
            group = rule.group;
            hindi = rule.hindi;
            String prefix = text.substring(0, Math.min(256, text.length())).toLowerCase(Locale.ROOT);
            warning = prefix.trim().startsWith("warning:") || prefix.contains("[warn]") || prefix.trim().startsWith("w:");
            score = (warning ? -100 : 0) + (prefix.contains("caused by:") ? 40 : 0)
                    + (prefix.trim().startsWith(">") ? 5 : 0)
                    - (title.equals("Dependency resolution failed") || title.equals("Manifest merge conflict")
                        || title.equals("Gradle daemon stopped") || title.equals("Resource linking failed") ? 15 : 0);
            advice = rule.advice;
            int start = Math.max(0, position - 48);
            int end = Math.min(text.length(), start + 240);
            evidence = (start > 0 ? "…" : "") + text.substring(start, end)
                    + (end < text.length() ? "…" : "");
        }
    }

    public static String read(InputStream stream) throws IOException {
        if (stream == null) throw new IOException("No input");
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] block = new byte[8192];
        int n;
        while ((n = stream.read(block)) != -1) {
            if (buffer.size() + n > LIMIT) throw new IllegalArgumentException("File exceeds 2 MiB.");
            buffer.write(block, 0, n);
        }
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(buffer.toByteArray())).toString();
        if (text.indexOf(0) >= 0) throw new IllegalArgumentException("Select a UTF-8 text log.");
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    private static final Pattern OUTCOME = Pattern.compile(
            "^\\s*(?:>\\s*)?BUILD (SUCCESSFUL|FAILED)(?:\\s+in\\s+.{1,120})?\\s*$",
            Pattern.CASE_INSENSITIVE);

    public static final class Result {
        public final List<Hit> hits;
        public final String outcome;
        public final Hit lead;
        public final int outcomeLine;
        Result(List<Hit> hits, String outcome, int line) {
            this.hits = Collections.unmodifiableList(hits);
            this.outcome = outcome;
            outcomeLine = line;
            Hit best = null;
            for (Hit h : hits) {
                if (h.warning || outcome.equals("MULTIPLE") || outcome.equals("SUCCESSFUL")) continue;
                if (best == null || h.score > best.score ||
                        (h.score == best.score && h.score >= 40)) best = h;
            }
            lead = best;
        }
        public String level(Hit h) {
            if (h.warning) return "Warning";
            if (!outcome.isEmpty() && !outcome.equals("FAILED")) return "Review";
            if (h == lead) return "Likely cause";
            if (lead != null && h.group.equals(lead.group) && Math.abs(h.line-lead.line)<=12)
                return "Possibly related to line " + lead.line;
            return "Other match";
        }
        public String severity(Hit h) {
            if (h.warning) return "Warning";
            return outcome.equals("SUCCESSFUL") || outcome.equals("MULTIPLE") ? "Info" : "Error";
        }
        public String summary() {
            String state = outcome.equals("MULTIPLE") ? "Multiple builds · Check one log at a time" : outcome.isEmpty() ? "Outcome unknown" : "BUILD " + outcome + " · line " + outcomeLine;
            return state + (hits.isEmpty() ? " · No rule matched" : " · " + hits.size() +
                    (hits.size()==1 ? " match" : " matches")) +
                    (lead==null ? "" : "\nCheck line " + lead.line + " first");
        }
        public String report(boolean hi) {
            StringBuilder b = new StringBuilder("BuildLens 0.3.0\n").append(summary()).append("\n");
            for (Hit h : hits) {
                b.append("\nLine ").append(h.line).append(" · ").append(severity(h)).append(" · ")
                    .append(level(h)).append("\n").append(h.title).append("\n").append(h.solution(hi)).append("\n");
            }
            return b.toString();
        }
    }

    public static List<Hit> scan(String text) throws IOException { return analyze(text).hits; }

    public static Result analyze(String text) throws IOException {
        String outcome = "";
        int outcomeLine = 0;
        int boundaries = 0;
        if (text.length() > LIMIT || text.getBytes(StandardCharsets.UTF_8).length > LIMIT)
            throw new IllegalArgumentException("Log exceeds 2 MiB.");
        if (text.trim().isEmpty()) throw new IllegalArgumentException("Paste a build log or choose Sample.");
        List<Hit> hits = new ArrayList<>();
        Matcher[] active = new Matcher[RULES.length];
        for (int i = 0; i < active.length; i++) active[i] = RULES[i].pattern.matcher("");
        BufferedReader reader = new BufferedReader(new StringReader(text));
        int number = 0;
        String row;
        while ((row = reader.readLine()) != null) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            number++;
            if (row.length() < 6) continue;
            if (row.indexOf(27) >= 0) row = ANSI.matcher(row).replaceAll("");
            Matcher end = OUTCOME.matcher(row);
            if (end.matches()) {
                outcome = ++boundaries > 1 ? "MULTIPLE" : end.group(1).toUpperCase(Locale.ROOT);
                outcomeLine = number;
            }
            for (int i = 0; i < active.length; i++) {
                Matcher m = active[i];
                if (m != null && m.reset(row).find()) {
                    hits.add(new Hit(number, RULES[i], row, m.start()));
                    active[i] = null;
                }
            }
        }
        return new Result(hits, outcome, outcomeLine);
    }
}
