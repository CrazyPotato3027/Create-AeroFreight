// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.editor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Keeps display labels separate from the raw NBT file names written to configuration. */
public final class CargoTemplateOptionFormatter {
    private CargoTemplateOptionFormatter() {
    }

    public static Map<String, String> parseSizes(List<String> details) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String detail : details) {
            int separator = detail.indexOf("|size=");
            if (separator <= 0) continue;
            result.put(detail.substring(0, separator), detail.substring(separator + 6));
        }
        return Map.copyOf(result);
    }

    public static String label(String file, Map<String, String> sizes, String unknownText) {
        String size = sizes.getOrDefault(file, "unknown");
        String displaySize = "unknown".equals(size) ? unknownText : size.replace('x', '×');
        return file + "（" + displaySize + "）";
    }

    public static String rawFile(String option, List<String> files, Map<String, String> sizes, String unknownText) {
        for (String file : files) {
            if (label(file, sizes, unknownText).equals(option)) return file;
        }
        return option;
    }
}
