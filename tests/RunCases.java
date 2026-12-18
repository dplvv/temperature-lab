import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Тесты отделены от программы. Каждый случай проверяется в собственной JVM. */
public final class RunCases {
    // Для зафиксированного набора достаточно строк без кавычек и обратных слешей.
    private static final Pattern STRING = Pattern.compile("\"([^\"\\\\]*)\"");

    static List<String> arguments(String value) {
        List<String> args = new ArrayList<>();
        if ("[]".equals(value)) {
            return args;
        }
        if (!value.startsWith("[") || !value.endsWith("]")) {
            throw new IllegalArgumentException(value);
        }
        var matcher = STRING.matcher(value);
        int start = 1;
        while (matcher.find()) {
            if (matcher.start() != start) {
                throw new IllegalArgumentException(value);
            }
            args.add(matcher.group(1));
            if (matcher.end() < value.length() - 1 && value.charAt(matcher.end()) != ',') {
                throw new IllegalArgumentException(value);
            }
            start = matcher.end() + 1;
        }
        if (start != value.length()) {
            throw new IllegalArgumentException(value);
        }
        return args;
    }

    private static String escaped(String value) {
        return value.replace("\\", "\\\\").replace("\r", "\\r").replace("\n", "\\n")
                .replace("\t", "\\t");
    }

    private static String sha(Path path) throws Exception {
        byte[] bytes = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path));
        return HexFormat.of().formatHex(bytes);
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2 || Runtime.version().feature() != 17) {
            throw new IllegalArgumentException("JDK 17: java tests/RunCases.java src/Temperature.java build [T01 ...]");
        }
        Path source = Path.of(args[0]);
        Path classes = Path.of(args[1]);
        Path cases = Path.of("tests/cases-v1.tsv");
        List<String> rows = Files.readAllLines(cases, StandardCharsets.UTF_8);
        Set<String> selected = new HashSet<>(Arrays.asList(args).subList(2, args.length));
        Set<String> ids = new HashSet<>();
        if (!rows.get(0).equals("id\trules\targs\tstdout\tstderr\texit\tboundary")) {
            throw new IOException("Ожидался файл сценариев v1");
        }
        System.err.println("source_sha256=" + sha(source));
        System.err.println("suite_sha256=" + sha(cases));
        System.err.println("class_sha256=" + sha(classes.resolve("Temperature.class")));
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        System.out.println("id\trules\targs\texpectedOut\tactualOut\texpectedErr\tactualErr"
                + "\texpectedExit\tactualExit\tstatus\tboundary");
        int failed = 0;
        Path out = Files.createTempFile("temperature-out-", ".txt");
        Path err = Files.createTempFile("temperature-err-", ".txt");
        try {
            for (String row : rows.subList(1, rows.size())) {
                String[] c = row.split("\t", -1);
                if (!selected.isEmpty() && !selected.contains(c[0])) {
                    continue;
                }
                if (!ids.add(c[0]) || c.length != 7) {
                    throw new IOException("Ошибка формата или повтор строки " + c[0]);
                }
                List<String> cmd = new ArrayList<>(List.of(java, "-cp", classes.toString(), "Temperature"));
                cmd.addAll(arguments(c[2]));
                Process proc = new ProcessBuilder(cmd).redirectOutput(out.toFile())
                        .redirectError(err.toFile()).start();
                proc.getOutputStream().close();
                boolean completed = proc.waitFor(5, TimeUnit.SECONDS);
                if (!completed) {
                    proc.destroyForcibly().waitFor();
                }
                String expected = c[3] + System.lineSeparator();
                String actual = Files.readString(out);
                String actualErr = Files.readString(err);
                String exit = completed ? String.valueOf(proc.exitValue()) : "TIMEOUT";
                boolean ok = actual.equals(expected) && actualErr.equals(c[4]) && c[5].equals(exit);
                if (!ok) {
                    failed++;
                }
                System.out.println(String.join("\t", c[0], c[1], c[2], escaped(expected), escaped(actual),
                        escaped(c[4]), escaped(actualErr), c[5], exit, ok ? "PASS" : "FAIL", c[6]));
            }
        } finally {
            Files.deleteIfExists(out);
            Files.deleteIfExists(err);
        }
        if (ids.isEmpty() || !ids.containsAll(selected)) {
            throw new IOException("Проверьте список ID");
        }
        System.err.printf("TOTAL=%d PASS=%d FAIL=%d%n", ids.size(), ids.size() - failed, failed);
        if (failed > 0) {
            System.exit(1);
        }
    }
}
