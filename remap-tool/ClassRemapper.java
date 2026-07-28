import java.io.*;
import java.nio.file.*;
import java.util.*;

public class ClassRemapper {

    // yarn class internal name (e.g. net/minecraft/block/BlockState) -> official internal name
    Map<String, String> classMap = new HashMap<>();

    public static void main(String[] args) throws Exception {
        if (args.length < 4) {
            System.out.println("Usage: ClassRemapper <intermediary-v2.tiny> <yarn.tiny> <client_mappings.txt> <srcDir> [outDir]");
            return;
        }
        new ClassRemapper().run(args[0], args[1], args[2], args[3], args.length > 4 ? args[4] : args[3]);
    }

    void run(String interTiny, String yarnTiny, String proguard, String srcDir, String outDir) throws Exception {
        loadMappings(interTiny, yarnTiny, proguard);
        System.out.println("Loaded " + classMap.size() + " class mappings");

        Path src = Paths.get(srcDir);
        Path out = Paths.get(outDir);
        if (!src.equals(out)) Files.createDirectories(out);

        List<Path> files = new ArrayList<>();
        Files.walk(src).filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".java")).forEach(files::add);
        System.out.println("Remapping " + files.size() + " files...");

        for (Path file : files) {
            Path relative = src.relativize(file);
            Path target = out.resolve(relative);
            if (!src.equals(out)) Files.createDirectories(target.getParent());
            String content = new String(Files.readAllBytes(file), "UTF-8");
            String result = remap(content);
            Files.write(target, result.getBytes("UTF-8"));
        }
        System.out.println("Done.");
    }

    void loadMappings(String interTiny, String yarnTiny, String proguard) throws Exception {
        // obf -> intermediary
        Map<String, String> obfToInter = new HashMap<>();
        // intermediary -> yarn
        Map<String, String> interToYarn = new HashMap<>();

        parseTinyTwoCol(interTiny, obfToInter);
        parseTinyTwoCol(yarnTiny, interToYarn);

        // obf -> official from ProGuard mappings
        Map<String, String> obfToOfficial = new HashMap<>();
        parseProguard(proguard, obfToOfficial);

        // build yarn -> official
        for (Map.Entry<String, String> e : obfToOfficial.entrySet()) {
            String obf = e.getKey();
            String official = e.getValue();
            String inter = obfToInter.get(obf);
            if (inter != null) {
                String yarn = interToYarn.get(inter);
                if (yarn != null && !yarn.equals(official)) {
                    classMap.put(yarn, official);
                }
            }
        }
    }

    void parseTinyTwoCol(String path, Map<String, String> map) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(path));
        for (String line : lines) {
            if (line.isEmpty() || line.startsWith("tiny")) continue;
            if (line.startsWith("c\t")) {
                String[] parts = line.split("\t");
                if (parts.length >= 3) {
                    map.put(parts[1], parts[2]);
                }
            }
        }
    }

    void parseProguard(String path, Map<String, String> map) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get(path));
        String currentOfficial = null;
        for (String line : lines) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (!line.startsWith(" ")) {
                // Class line: official -> obf:
                String trimmed = line.trim();
                int arrow = trimmed.indexOf(" -> ");
                if (arrow > 0) {
                    int colon = trimmed.indexOf(':', arrow);
                    if (colon > 0) {
                        String official = trimmed.substring(0, arrow);
                        String obf = trimmed.substring(arrow + 4, colon);
                        map.put(obf, official.replace('.', '/'));
                    }
                }
            }
        }
    }

    String remap(String content) {
        StringBuilder sb = new StringBuilder(content);
        // Replace longer paths first to avoid partial replacements
        List<Map.Entry<String, String>> entries = new ArrayList<>(classMap.entrySet());
        entries.sort((a, b) -> Integer.compare(b.getKey().length(), a.getKey().length()));

        for (Map.Entry<String, String> e : entries) {
            String yarnSlash = e.getKey();
            String officialSlash = e.getValue();
            String yarnDot = yarnSlash.replace('/', '.');
            String officialDot = officialSlash.replace('/', '.');

            // Replace fully qualified references (both slash and dot forms)
            replaceAll(sb, yarnDot, officialDot);
            replaceAll(sb, yarnSlash, officialSlash);
        }
        return sb.toString();
    }

    void replaceAll(StringBuilder sb, String from, String to) {
        int idx = 0;
        while ((idx = sb.indexOf(from, idx)) != -1) {
            sb.replace(idx, idx + from.length(), to);
            idx += to.length();
        }
    }
}
