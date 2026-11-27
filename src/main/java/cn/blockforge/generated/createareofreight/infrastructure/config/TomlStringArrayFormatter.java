// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.config;

import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps human-edited string arrays one entry per line without rewriting unrelated TOML content. */
public final class TomlStringArrayFormatter {
    private record Target(Path relativePath, String key) {}

    private static final List<Target> TARGETS = List.of(
            new Target(Path.of(ModConfigs.CONFIG_DIRECTORY,
                    cn.blockforge.generated.createareofreight.RewardPoolWeightsConfig.FILE_NAME), "poolWeights"),
            new Target(Path.of(ModConfigs.CONFIG_DIRECTORY, "orders",
                    "create_aerofreight-normal-order-templates-common.toml"), "orders"),
            new Target(Path.of(ModConfigs.CONFIG_DIRECTORY, "orders",
                    "create_aerofreight-special-order-templates-common.toml"), "orders"),
            new Target(Path.of(ModConfigs.CONFIG_DIRECTORY, "orders",
                    cn.blockforge.generated.createareofreight.CargoPlacementConfig.FILE_NAME), "files"),
            new Target(Path.of(ModConfigs.CONFIG_DIRECTORY, "stations",
                    "create_aerofreight-wild-station-structures-common.toml"), "structures")
    );

    private TomlStringArrayFormatter() {}

    public static int formatManagedFiles() throws IOException {
        Path configRoot = FMLPaths.CONFIGDIR.get().toAbsolutePath().normalize();
        int changed = 0;
        for (Target target : TARGETS) {
            Path path = configRoot.resolve(target.relativePath()).normalize();
            if (path.startsWith(configRoot) && format(path, target.key())) changed++;
        }
        return changed;
    }

    public static boolean formatLoadedFile(String configFileName) throws IOException {
        if (configFileName == null || configFileName.isBlank()) return false;
        String normalized = configFileName.replace('\\', '/');
        for (Target target : TARGETS) {
            String expected = target.relativePath().toString().replace('\\', '/');
            if (!normalized.equals(expected)) continue;
            Path root = FMLPaths.CONFIGDIR.get().toAbsolutePath().normalize();
            return format(root.resolve(target.relativePath()).normalize(), target.key());
        }
        return false;
    }

    static boolean format(Path path, String key) throws IOException {
        if (!Files.isRegularFile(path)) return false;
        String source = Files.readString(path, StandardCharsets.UTF_8);
        String formatted = formatArray(source, key);
        if (source.equals(formatted)) return false;
        atomicWrite(path, formatted);
        return true;
    }

    static String formatArray(String source, String key) {
        Pattern assignment = Pattern.compile("(?m)^(\\h*)" + Pattern.quote(key) + "\\h*=\\h*\\[");
        Matcher matcher = assignment.matcher(source);
        if (!matcher.find()) return source;
        int opening = source.indexOf('[', matcher.start());
        int closing = findArrayEnd(source, opening);
        if (opening < 0 || closing < 0) return source;
        List<String> values = rawStringValues(source, opening + 1, closing);
        if (values == null) return source;

        String indent = matcher.group(1);
        String newline = source.contains("\r\n") ? "\r\n" : "\n";
        StringBuilder array = new StringBuilder("[").append(newline);
        for (String value : values) {
            array.append(indent).append("    ").append(value).append(',').append(newline);
        }
        array.append(indent).append(']');
        return source.substring(0, opening) + array + source.substring(closing + 1);
    }

    private static int findArrayEnd(String source, int opening) {
        boolean inString = false;
        boolean escaped = false;
        for (int index = opening + 1; index < source.length(); index++) {
            char current = source.charAt(index);
            if (inString) {
                if (escaped) escaped = false;
                else if (current == '\\') escaped = true;
                else if (current == '"') inString = false;
            } else if (current == '"') inString = true;
            else if (current == ']') return index;
        }
        return -1;
    }

    /** Returns raw quoted strings, or null when the array contains unsupported values/comments. */
    private static List<String> rawStringValues(String source, int start, int end) {
        List<String> values = new ArrayList<>();
        int index = start;
        while (index < end) {
            char current = source.charAt(index);
            if (Character.isWhitespace(current) || current == ',') { index++; continue; }
            if (current != '"') return null;
            int valueStart = index++;
            boolean escaped = false;
            boolean closed = false;
            while (index < end) {
                current = source.charAt(index++);
                if (escaped) escaped = false;
                else if (current == '\\') escaped = true;
                else if (current == '"') { closed = true; break; }
            }
            if (!closed) return null;
            values.add(source.substring(valueStart, index));
        }
        return values;
    }

    private static void atomicWrite(Path path, String text) throws IOException {
        Path temporary = path.resolveSibling(path.getFileName() + ".format.tmp");
        Files.writeString(temporary, text, StandardCharsets.UTF_8);
        try {
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
