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
        final String title, advice;
        Rule(String regex, String title, String advice) {
            pattern = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
            this.title = title;
            this.advice = advice;
        }
    }
    private static final Rule[] RULES = {
        new Rule("gradlew(?:\\.bat)?[^\\n]{0,60}(?:no such file|not found|is not recognized)", "Gradle launcher missing",
            "Open the folder containing settings.gradle or settings.gradle.kts. Check for gradlew and gradle/wrapper. Restore missing files from the same trusted project revision. If gradlew exists, check its line endings and shell path."),
        new Rule("gradlew.{0,20}permission denied|permission denied.{0,20}gradlew", "Launcher permission denied",
            "Check that the project is in executable storage. For a trusted wrapper on a Unix filesystem, run chmod +x gradlew in the project root."),
        new Rule("org\\.gradle\\.wrapper\\.GradleWrapperMain|gradle-wrapper\\.jar.{0,30}(missing|not found)", "Wrapper class unavailable",
            "Check gradle/wrapper/gradle-wrapper.jar and the launcher classpath. Restore the matching wrapper set from version control."),
        new Rule("network is unreachable|unknownhostexception|could not resolve host|name or service not known", "Network or DNS unavailable",
            "Check the failing host and network access. A wrapper download needs a cached distribution or network access even when Gradle tasks use offline mode."),
        new Rule("\\b(?:received status code 429 from server|http(?:/[0-9.]{1,8})?[ \\t]+429[ \\t]+too many requests)\\b", "Too many requests (HTTP 429)",
            "The server is limiting requests. Pause retries and follow any Retry-After delay. For dependency downloads, reuse the Gradle cache and check for parallel builds fetching the same files."),
        new Rule("no cached version .{0,512}offline mode|no cached resource .{0,512}offline mode", "Dependency missing offline",
            "Check which dependency and version the log names. Populate the cache from the configured trusted repository before retrying offline."),
        new Rule("sdk location not found|android_home is not set", "Android SDK path missing",
            "Check the SDK path in the IDE and sdk.dir in local.properties. Use the installed SDK directory on this device."),
        new Rule("failed to find target with hash string|platforms;android-\\d+.{0,512}(?:missing|not installed)|failed to find platform sdk", "Android platform unavailable",
            "Check compileSdk and the SDK folder. Install the requested platform using the SDK manager for this host."),
        new Rule("android gradle plugin requires java|requires jvm runtime version|invalid source release|invalid target release|unsupported class file major version", "Java compatibility issue",
            "Compare the JVM shown by ./gradlew --version with the build plugin requirements and Java toolchain. The IDE may use a different JDK from your terminal."),
        new Rule("minimum supported gradle version|requires gradle version", "Gradle version mismatch",
            "Compare the required version in the log with distributionUrl in gradle/wrapper/gradle-wrapper.properties. Use a wrapper compatible with your plugin."),
        new Rule("outofmemoryerror|java heap space|gc overhead limit exceeded", "Build ran out of memory",
            "Identify the failing process. Close unused apps and reduce concurrent Gradle workers before increasing heap limits on a phone."),
        new Rule("no space left on device|insufficient disk space", "Storage exhausted",
            "Check space on both the project and cache volumes. Back up source files before removing generated outputs."),
        new Rule("manifest merger failed|uses-sdk:minSdkVersion .{0,512}cannot be smaller", "Manifest merge conflict",
            "Read the merger report for the conflicting library or attribute. Compare minimum SDK requirements before changing device support."),
        new Rule("duplicate class .{0,512}found in|program type already present", "Duplicate classes",
            "Find both modules named in the error. Inspect the dependency tree and align versions before excluding a dependency."),
        new Rule("android resource linking failed|aapt2?.{0,512}error:|error: resource .{0,512}not found", "Resource linking failed",
            "Start at the first file and line reported by AAPT. Check resource names, XML references and the selected build variant."),
        new Rule("cannot find symbol|unresolved reference", "Missing code reference",
            "Check the first reported symbol, its import, module dependencies and generated sources for this variant."),
    };
    public static final class Hit {
        public final int line;
        public final String title, advice, evidence;
        Hit(int line, Rule rule, String text, int position) {
            this.line = line;
            title = rule.title;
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

    public static List<Hit> scan(String text) throws IOException {
        if (text.length() > LIMIT || text.getBytes(StandardCharsets.UTF_8).length > LIMIT)
            throw new IllegalArgumentException("Log exceeds 2 MiB.");
        if (text.trim().isEmpty()) throw new IllegalArgumentException("Paste a build log or choose Sample.");
        List<Hit> hits = new ArrayList<>();
        Matcher[] active = new Matcher[RULES.length];
        for (int i = 0; i < active.length; i++) active[i] = RULES[i].pattern.matcher("");
        BufferedReader reader = new BufferedReader(new StringReader(text));
        int number = 0;
        String row;
        while (hits.size() < RULES.length && (row = reader.readLine()) != null) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            number++;
            if (row.length() < 6) continue;
            if (row.indexOf(27) >= 0) row = ANSI.matcher(row).replaceAll("");
            for (int i = 0; i < active.length; i++) {
                Matcher m = active[i];
                if (m != null && m.reset(row).find()) {
                    hits.add(new Hit(number, RULES[i], row, m.start()));
                    active[i] = null;
                }
            }
        }
        return hits;
    }
}
