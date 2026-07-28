import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class ClassRemapper {

    // yarn/obf/inter class dot name -> official dot name (fully qualified only)
    Map<String, String> classMap = new HashMap<>();

    // Matches identifiers and dot-separated qualified names.
    static final Pattern IDENT_PATTERN = Pattern.compile(
        "\\b(?:[a-zA-Z_$][\\w$]*\\.)+[a-zA-Z_$][\\w$]*\\b|\\b[a-zA-Z_$][\\w$]{1,}\\b"
    );

    static final Pattern IMPORT_PATTERN = Pattern.compile(
        "^(\\s*import\\s+(?:static\\s+)?)([a-zA-Z_$][\\w$]*(?:\\.[a-zA-Z_$][\\w$]*)*)(\\s*;.*)$"
    );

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

        int count = 0;
        for (Path file : files) {
            Path relative = src.relativize(file);
            Path target = out.resolve(relative);
            if (!src.equals(out)) Files.createDirectories(target.getParent());
            String content = new String(Files.readAllBytes(file), "UTF-8");
            String result = remap(content);
            Files.write(target, result.getBytes("UTF-8"));
            count++;
            if (count % 100 == 0) System.out.println("  " + count + "/" + files.size());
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
                if (yarn != null) {
                    classMap.put(yarn.replace('/', '.'), official);
                }
            }
        }

        // build intermediary -> official
        for (Map.Entry<String, String> e : obfToInter.entrySet()) {
            String obf = e.getKey();
            String inter = e.getValue();
            String official = obfToOfficial.get(obf);
            if (official != null) {
                classMap.put(inter.replace('/', '.'), official);
            }
        }

        // build obf -> official (skip single-component names to avoid collisions)
        for (Map.Entry<String, String> e : obfToOfficial.entrySet()) {
            String obf = e.getKey();
            String official = e.getValue();
            String obfDot = obf.replace('/', '.');
            // Skip single-component obfuscated names (they collide with local variables)
            if (obfDot.lastIndexOf('.') < 0) continue;
            classMap.put(obfDot, official);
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
                        map.put(obf, official);
                    }
                }
            }
        }
    }

    String remap(String content) {
        // Split into lines
        String[] lines = content.split("\n", -1);

        // First pass: collect imports and build short-name -> official-full-name mapping
        Map<String, String> shortNameMap = new HashMap<>();
        for (String line : lines) {
            Matcher m = IMPORT_PATTERN.matcher(line);
            if (m.matches()) {
                String yarnName = m.group(2);
                String officialName = classMap.get(yarnName);
                if (officialName == null) {
                    // Try inner class: remap outer part
                    int lastDot = yarnName.lastIndexOf('.');
                    if (lastDot > 0) {
                        String outer = yarnName.substring(0, lastDot);
                        String inner = yarnName.substring(lastDot + 1);
                        String officialOuter = classMap.get(outer);
                        if (officialOuter != null) {
                            officialName = officialOuter + "." + inner;
                        }
                    }
                }
                if (officialName != null) {
                    // Store short name mapping using YARN short name (not official)
                    int lastDot = yarnName.lastIndexOf('.');
                    if (lastDot > 0) {
                        String shortName = yarnName.substring(lastDot + 1);
                        shortNameMap.put(shortName, officialName);
                    } else {
                        shortNameMap.put(yarnName, officialName);
                    }
                }
            }
        }

        // Second pass: remap each line
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            result.append(remapLine(lines[i], shortNameMap));
            if (i < lines.length - 1) result.append('\n');
        }
        return result.toString();
    }

    String remapLine(String line, Map<String, String> shortNameMap) {
        // Skip pure comment lines
        String trimmed = line.trim();
        if (trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed.startsWith("*")) {
            return line;
        }

        // Handle import statements specially
        Matcher importMatcher = IMPORT_PATTERN.matcher(line);
        if (importMatcher.matches()) {
            String prefix = importMatcher.group(1);
            String className = importMatcher.group(2);
            String suffix = importMatcher.group(3);
            // Remap the fully qualified name
            String remapped = classMap.get(className);
            if (remapped != null) {
                return prefix + remapped + suffix;
            }
            // Try remapping just the class part (for inner classes like Outer.Inner)
            int lastDot = className.lastIndexOf('.');
            if (lastDot > 0) {
                String outer = className.substring(0, lastDot);
                String inner = className.substring(lastDot + 1);
                String remappedOuter = classMap.get(outer);
                if (remappedOuter != null) {
                    return prefix + remappedOuter + "." + inner + suffix;
                }
            }
            return line;
        }

        // Find string/comment regions to protect
        List<int[]> protectedRegions = new ArrayList<>();
        boolean inString = false;
        boolean inChar = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inString) {
                if (c == '\\') i++; // skip escaped
                else if (c == '"') { protectedRegions.add(new int[]{protectedRegions.get(protectedRegions.size()-1)[0], i+1}); inString = false; }
            } else if (inChar) {
                if (c == '\\') i++;
                else if (c == '\'') { inChar = false; }
            } else {
                if (c == '"') { protectedRegions.add(new int[]{i, -1}); inString = true; }
                else if (c == '\'') { inChar = true; }
                else if (c == '/' && i+1 < line.length() && line.charAt(i+1) == '/') {
                    protectedRegions.add(new int[]{i, line.length()});
                    break;
                }
            }
        }

        // Build result, skipping protected regions
        StringBuilder sb = new StringBuilder();
        int pos = 0;
        for (int[] region : protectedRegions) {
            if (region[1] == -1) continue; // unclosed string, skip
            sb.append(remapSegment(line.substring(pos, region[0]), shortNameMap));
            sb.append(line.substring(region[0], region[1]));
            pos = region[1];
        }
        sb.append(remapSegment(line.substring(pos), shortNameMap));
        return sb.toString();
    }

    String remapSegment(String segment, Map<String, String> shortNameMap) {
        Matcher m = IDENT_PATTERN.matcher(segment);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String matched = m.group();
            // Skip single-letter identifiers (they're local variables, not class names)
            if (matched.length() < 2) continue;
            // First try fully qualified map
            String replacement = classMap.get(matched);
            if (replacement == null) {
                // Then try short name map
                replacement = shortNameMap.get(matched);
            }
            if (replacement != null) {
                m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
            } else {
                m.appendReplacement(sb, Matcher.quoteReplacement(matched));
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
