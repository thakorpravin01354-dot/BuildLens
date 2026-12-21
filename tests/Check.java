import dev.buildlens.offline.Analyzer;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import static dev.buildlens.offline.Analyzer.*;

class Check {
    static int count;
    static void check(boolean condition) {
        if (!condition) throw new AssertionError("Failed check " + (count+1));
        count++;
    }
    static void reject(byte[] bytes) throws Exception {
        try { Analyzer.read(new ByteArrayInputStream(bytes)); throw new AssertionError(); }
        catch (IllegalArgumentException | java.nio.charset.CharacterCodingException expected) {count++;}
    }
    static String load(String name) throws Exception {
        try(InputStream input = Files.newInputStream(Paths.get("tests", name))) {return Analyzer.read(input);}
    }
    public static void main(String[] args) throws Exception {
        for(String item : Files.readAllLines(Paths.get("tests/cases.tsv"))) {
            String[] p = item.split("\t");
            List<Hit> hits = scan(p[0]);
            check(hits.size()==1 && hits.get(0).title.equals(p[1]) && hits.get(0).line==1);
        }
        check(count==16);
        String rate = "Received status code 429 from server: Too Many Requests";
        List<Hit> limited = scan("Starting build\n" + rate + "\n" + rate + "\nSDK location not found");
        check(limited.size()==2 && limited.get(0).line==2 && limited.get(1).line==4);
        check(scan("HTTP/1.1 429 Too Many Requests").get(0).title.equals("Too many requests (HTTP 429)"));
        check(scan("HTTP 429 Too Many Requests").size()==1);
        for (String ok : new String[]{"429 actionable tasks: 429 executed", "HTTP 4290 Too Many Requests",
                "Received status code 404 from server: Not Found", "example.java:429", "BUILD SUCCESSFUL in 429ms"})
            check(scan(ok).isEmpty());
        check(scan(SAMPLE).get(0).line==2 && scan(SAMPLE).get(0).title.equals("Gradle launcher missing"));
        check(load("sample.txt").trim().equals(SAMPLE));
        List<Hit> hits = scan(load("multiple.txt"));
        check(hits.size()==2 && hits.get(0).line==2 && hits.get(1).line==4);
        for(String s:new String[]{"BUILD SUCCESSFUL","exit code 127","./gradlew assembleDebug"}) check(scan(s).isEmpty());
        check(scan("start\r\n\r\033[31mSDK location not found\033[0m").get(0).evidence.equals("SDK location not found"));
        check(scan("start\r\n\rSDK location not found").get(0).line==3);
        reject(new byte[LIMIT+1]);
        reject(new byte[]{0,1});
        reject(new byte[]{(byte)0xc3});
        byte[] full=new byte[LIMIT]; Arrays.fill(full,(byte)'a');
        check(Analyzer.read(new ByteArrayInputStream(full)).length()==LIMIT);
        check(scan("a".repeat(LIMIT-19)+"java heap space").get(0).evidence.endsWith("java heap space"));
        check(scan("\n".repeat(50000)+"SDK LOCATION NOT FOUND").get(0).line==50001);
        try {scan("   ");throw new AssertionError();}catch(IllegalArgumentException ok){count++;}
        System.out.println("PASS " + count + " host checks");
    }
}
