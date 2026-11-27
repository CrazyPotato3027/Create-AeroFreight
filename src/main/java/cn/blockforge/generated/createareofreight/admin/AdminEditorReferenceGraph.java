// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.admin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Pure helpers for the editor's cross-file references and first-class reward-pool identities. */
public final class AdminEditorReferenceGraph {
    public record RewardPoolDefinition(String id, String file) {
    }

    private AdminEditorReferenceGraph() {
    }

    public static String encodePoolDefinition(String id, String file) {
        return id.trim() + "|file=" + file.trim();
    }

    public static RewardPoolDefinition parsePoolDefinition(String raw) {
        String[] parts = raw.split("\\|", -1);
        String id = parts.length == 0 ? "" : parts[0].trim();
        String file = "";
        for (int index = 1; index < parts.length; index++) {
            int separator = parts[index].indexOf('=');
            if (separator <= 0) continue;
            if (parts[index].substring(0, separator).trim().equalsIgnoreCase("file")) {
                file = parts[index].substring(separator + 1).trim();
            }
        }
        return new RewardPoolDefinition(id, file);
    }

    public static Map<String, String> poolFilesById(List<String> definitions) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String raw : definitions) {
            RewardPoolDefinition definition = parsePoolDefinition(raw);
            if (!definition.id().isBlank()) result.put(definition.id(), definition.file());
        }
        return result;
    }

    public static String poolIdForFile(List<String> definitions, String file) {
        return poolFilesById(definitions).entrySet().stream()
                .filter(entry -> entry.getValue().equals(file))
                .map(Map.Entry::getKey).findFirst().orElse(file);
    }

    public static List<String> renamePoolDefinition(List<String> definitions, String previousId, String nextId) {
        List<String> result = new ArrayList<>(definitions.size());
        for (String raw : definitions) {
            RewardPoolDefinition definition = parsePoolDefinition(raw);
            result.add(definition.id().equals(previousId)
                    ? encodePoolDefinition(nextId, definition.file()) : raw);
        }
        return result;
    }

    public static String replaceOrderRewardPool(String raw, String previousId, String nextId) {
        return replacePipeValue(raw, List.of("rewardpool", "pool"), previousId, nextId);
    }

    public static boolean orderUsesRewardPool(String raw, String poolId) {
        return pipeValueEquals(raw, List.of("rewardpool", "pool"), poolId);
    }

    public static boolean modifierUsesRewardPoolFile(String raw, String file) {
        return pipeValueEquals(raw, List.of("rewardpool", "pool", "file"), file);
    }

    private static String replacePipeValue(String raw, List<String> keys, String previous, String next) {
        String[] parts = raw.split("\\|", -1);
        boolean changed = false;
        for (int index = 1; index < parts.length; index++) {
            int separator = parts[index].indexOf('=');
            if (separator <= 0) continue;
            String key = parts[index].substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String value = parts[index].substring(separator + 1).trim();
            if (keys.contains(key) && value.equals(previous)) {
                parts[index] = parts[index].substring(0, separator + 1) + next;
                changed = true;
            }
        }
        return changed ? String.join("|", parts) : raw;
    }

    private static boolean pipeValueEquals(String raw, List<String> keys, String expected) {
        String[] parts = raw.split("\\|", -1);
        for (int index = 1; index < parts.length; index++) {
            int separator = parts[index].indexOf('=');
            if (separator <= 0) continue;
            String key = parts[index].substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String value = parts[index].substring(separator + 1).trim();
            if (keys.contains(key) && value.equals(expected)) return true;
        }
        return false;
    }
}
