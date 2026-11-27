// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.minecraft.CargoTemplateService;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Server-side source-station restrictions keyed by the cargo file's relative name. */
public final class CargoPlacementConfig {
    public static final String FILE_NAME = "create_aerofreight-cargo-placement-common.toml";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> FILES;
    private static volatile Snapshot cached;

    static {
        var builder = new ModConfigSpec.Builder();
        FILES = builder.comment(
                        "根据发货配送站核心所在的维度和群系限制货柜 NBT。空白或省略的条件不受限制。",
                        "维度、群系均可填多个 ID，以逗号分隔；群系也支持 #群系标签。两栏均填写时需同时满足。",
                        "配置适用于普通和特殊订单的货物文件。词条订单沿用原有生成规则。",
                        "示例：\"large.nbt|dimensions=minecraft:overworld,minecraft:the_end|biomes=minecraft:plains,#minecraft:is_end\"。")
                .defineListAllowEmpty("files", List::of, () -> "",
                        value -> value instanceof String row && (isLegacyModifierRow(row) || parse(row) != null));
        SPEC = builder.build();
    }

    private CargoPlacementConfig() {}

    private record Snapshot(List<? extends String> raw, Map<String, StationLocationFilter> rules) {}
    private record Entry(String file, StationLocationFilter filter) {}

    public static String fileKey(String name) {
        String file = name.trim().replace('\\', '/');
        if (file.isBlank() || file.equals(".") || file.equals("..") || file.contains("/")
                || file.contains(":") || file.contains("|") || file.chars().anyMatch(Character::isISOControl)) return "";
        file = file.toLowerCase(Locale.ROOT);
        return file.endsWith(".nbt") ? file : file + ".nbt";
    }

    public static String entryKey(String row) {
        Entry entry = parse(row);
        return entry == null ? "" : entry.file();
    }

    public static boolean isLegacyModifierRow(String row) {
        int separator = row.indexOf('|');
        String file = separator < 0 ? row : row.substring(0, separator);
        return file.trim().replace('\\', '/').toLowerCase(Locale.ROOT).startsWith("modifier/");
    }

    public static List<String> configuredRows() {
        return List.copyOf(FILES.get().stream().filter(row -> !isLegacyModifierRow(row)).toList());
    }

    private static Entry parse(String row) {
        String[] fields = row.split("\\|", -1);
        String name = fileKey(fields[0]);
        if (name.isEmpty()) return null;
        String dimensions = null, biomes = null;
        for (int i = 1; i < fields.length; i++) {
            String[] field = fields[i].split("=", 2);
            if (field.length != 2) return null;
            String key = field[0].trim().toLowerCase(Locale.ROOT);
            if (key.equals("dimensions") && dimensions == null) dimensions = field[1].trim();
            else if (key.equals("biomes") && biomes == null) biomes = field[1].trim();
            else return null;
        }
        try {
            return new Entry(name, StationLocationFilter.parse(dimensions == null ? "" : dimensions, biomes == null ? "" : biomes));
        } catch (RuntimeException invalid) {
            return null;
        }
    }

    private static Map<String, StationLocationFilter> rules() {
        if (!SPEC.isLoaded()) return Map.of();
        List<? extends String> raw = FILES.get();
        Snapshot snapshot = cached;
        if (snapshot != null && snapshot.raw().equals(raw)) return snapshot.rules();
        Map<String, StationLocationFilter> rules = new LinkedHashMap<>();
        for (String row : raw) {
            Entry entry = parse(row);
            if (entry != null) rules.putIfAbsent(entry.file(), entry.filter());
        }
        snapshot = new Snapshot(List.copyOf(raw), Map.copyOf(rules));
        cached = snapshot;
        return snapshot.rules();
    }

    public static Predicate<String> atStation(ServerLevel level, BlockPos core) {
        return atStation(level, () -> core);
    }

    public static Predicate<String> atWildStation(ServerLevel level, BlockPos anchor) {
        return atStation(level, () -> DispatchStationBlock.stationCorePosition(level, anchor));
    }

    private static Predicate<String> atStation(ServerLevel level, Supplier<BlockPos> corePosition) {
        var rules = rules();
        if (rules.isEmpty()) return file -> true;
        var dimension = level.dimension().location();
        return new Predicate<>() {
            private Holder<Biome> biome;

            @Override public boolean test(String file) {
                StationLocationFilter rule = rules.get(fileKey(file));
                if (rule == null) return true;
                if (!rule.allowsDimension(dimension)) return false;
                if (rule.hasBiomeFilter() && biome == null) {
                    BlockPos core = corePosition.get();
                    var chunk = level.getChunkSource().getChunkNow(core.getX() >> 4, core.getZ() >> 4);
                    biome = chunk == null ? level.getUncachedNoiseBiome(QuartPos.fromBlock(core.getX()),
                            QuartPos.fromBlock(core.getY()), QuartPos.fromBlock(core.getZ())) : level.getBiome(core);
                }
                return rule.allowsBiome(biome);
            }
        };
    }

    public static String normalFile(String selectedFile, int width, int height, int length) {
        return selectedFile == null || selectedFile.isBlank() ? CargoTemplateService.defaultTemplate(width, height, length) : selectedFile;
    }
}
