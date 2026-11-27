// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.LinkedHashSet;

/** 野外配送站外部 NBT 与生成参数。 */
public final class WildStationStructureConfig {
    public record Entry(String file, boolean enabled, int minimumDistance, double chance,
                        Set<ResourceLocation> dimensions, Set<ResourceLocation> biomes, Set<TagKey<Biome>> biomeTags) {
        public boolean allowsDimension(ResourceLocation dimension, boolean defaultStructure) {
            return dimensions.isEmpty() ? !defaultStructure || dimension.equals(Level.OVERWORLD.location())
                    : dimensions.contains(dimension);
        }

        public boolean allowsBiome(Holder<Biome> biome, boolean defaultStructure) {
            if (biomes.isEmpty() && biomeTags.isEmpty()) {
                return !defaultStructure || !dimensions.isEmpty() || biome.is(BiomeTags.IS_OVERWORLD);
            }
            return biome.unwrapKey().map(key -> biomes.contains(key.location())).orElse(false)
                    || biomeTags.stream().anyMatch(biome::is);
        }
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> STRUCTURES;
    private static volatile Snapshot snapshot;
    private static final int BASE_STRUCTURE_DISTANCE = 512;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        STRUCTURES = builder.comment(
                        "野外配送站结构模板。格式：NBT文件名|enabled=true/false|minimumDistance=最小生成距离（方块）|chance=生成几率。",
                        "dimensions 可列出多个维度 ID；biomes 可列出多个群系 ID 或 #群系标签，均以逗号分隔。",
                        "内置结构集省略 dimensions 时限主世界；两项都省略时使用原有主世界群系标签。指定维度时，省略 biomes 表示该维度内不额外限制群系。",
                        "NBT 文件放入 config/CreateAeroFreight/structures/wildedispatchstaions；只由本模组读取。",
                        "chance 可写为 0.7 或 70%；它是每个原版结构候选点的绝对概率。",
                        "minimumDistance 默认且最小为 512；更大数值会在既有结构网格上稀疏候选，不会强制加载区块。",
                        "示例：structures = [\"harbor.nbt|enabled=true|minimumDistance=512|chance=70%|dimensions=minecraft:overworld,example:sky|biomes=#minecraft:is_ocean,minecraft:beach\"]。",
                        "只有 enabled=true 的条目参与选择；若选中的样式不满足自身距离网格，本次候选不会生成站点。",
                        "结构文件名不可包含目录路径，也不可使用 .. 跳出配置目录。",
                        "当所有 chance 之和小于 1 时，剩余概率不生成站点；总和大于 1 时按各条目的相对权重选择。",
                        "NBT 需要包含野外配送站核心和货运平台；连续平台区域最多识别 8 组，并按由北到南、由西向东编号。",
                        "支持原版结构 NBT 和机械动力蓝图 NBT；机械动力本身不会主动扫描此目录。")
                .defineListAllowEmpty("structures", () -> List.of(
                        "default.nbt|minimumDistance=512|chance=1.0"),
                        value -> value instanceof String text && parse(text) != null);
        SPEC = builder.build();
    }

    private WildStationStructureConfig() {}

    private record Snapshot(List<? extends String> raw, List<Entry> entries, String placementRules) {}

    public static List<Entry> entries() {
        return current().entries();
    }

    public static String placementRules() {
        return SPEC.isLoaded() ? current().placementRules() : "";
    }

    private static Snapshot current() {
        List<? extends String> raw = STRUCTURES.get();
        Snapshot current = snapshot;
        if (current == null || !raw.equals(current.raw())) {
            List<Entry> parsed = new ArrayList<>();
            for (String line : raw) {
                Entry entry = parse(line);
                if (entry != null && entry.enabled()) parsed.add(entry);
            }
            boolean restricted = parsed.stream().anyMatch(entry -> !entry.dimensions().isEmpty()
                    || !entry.biomes().isEmpty() || !entry.biomeTags().isEmpty());
            String rules = restricted ? java.util.UUID.nameUUIDFromBytes(String.join("\0", raw)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString() : "";
            current = new Snapshot(List.copyOf(raw), List.copyOf(parsed), rules);
            snapshot = current;
        }
        return current;
    }

    /** 对候选区块作确定性选择，保证世界生成和未加载目的地预测得到相同结果。 */
    public static Entry select(long worldSeed, ChunkPos candidateChunk) {
        List<Entry> entries = entries();
        double total = entries.stream().mapToDouble(Entry::chance).sum();
        double unit = unit(mix(worldSeed ^ candidateChunk.toLong() ^ 0x68E31DA4B72F019DL));
        double ticket = total > 1.0D ? unit * total : unit;
        Entry selected = null;
        for (Entry entry : entries) {
            ticket -= entry.chance();
            if (ticket < 0.0D) {
                selected = entry;
                break;
            }
        }
        if (selected == null || !passesDistanceGrid(candidateChunk, selected.minimumDistance())) return null;
        return selected;
    }

    private static boolean passesDistanceGrid(ChunkPos chunk, int minimumDistance) {
        int stride = Math.max(1, (minimumDistance + BASE_STRUCTURE_DISTANCE - 1) / BASE_STRUCTURE_DISTANCE);
        if (stride == 1) return true;
        int regionX = Math.floorDiv(chunk.x, 36);
        int regionZ = Math.floorDiv(chunk.z, 36);
        return Math.floorMod(regionX, stride) == 0 && Math.floorMod(regionZ, stride) == 0;
    }

    public static Entry parse(String text) {
        if (text == null || text.isBlank()) return null;
        String[] parts = text.split("\\|");
        String file = parts[0].trim();
        if (file.isBlank() || file.contains("/") || file.contains("\\\\") || file.contains("..")) return null;
        if (!file.toLowerCase(Locale.ROOT).endsWith(".nbt")) file += ".nbt";
        int minimumDistance = BASE_STRUCTURE_DISTANCE;
        double chance = 1.0D;
        boolean enabled = true;
        Set<ResourceLocation> dimensions = new LinkedHashSet<>();
        Set<ResourceLocation> biomes = new LinkedHashSet<>();
        Set<TagKey<Biome>> tags = new LinkedHashSet<>();
        try {
            for (int i = 1; i < parts.length; i++) {
                int separator = parts[i].indexOf('=');
                if (separator <= 0) continue;
                String key = parts[i].substring(0, separator).trim().toLowerCase(Locale.ROOT);
                String value = parts[i].substring(separator + 1).trim();
                if (key.equals("minimumdistance") || key.equals("mindistance") || key.equals("distance")) {
                    minimumDistance = Integer.parseInt(value);
                } else if (key.equals("chance") || key.equals("probability")) {
                    chance = parseChance(value);
                } else if (key.equals("enabled") || key.equals("enable")) {
                    if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) return null;
                    enabled = Boolean.parseBoolean(value);
                } else if (key.equals("dimensions")) {
                    StationLocationFilter.parseIds(value, dimensions, null);
                } else if (key.equals("biomes")) {
                    StationLocationFilter.parseIds(value, biomes, tags);
                }
            }
        } catch (RuntimeException exception) {
            return null;
        }
        if (minimumDistance < BASE_STRUCTURE_DISTANCE || minimumDistance > 100_000
                || !Double.isFinite(chance) || chance <= 0.0D || chance > 1.0D) return null;
        return new Entry(file, enabled, minimumDistance, chance, Set.copyOf(dimensions), Set.copyOf(biomes), Set.copyOf(tags));
    }


    private static double parseChance(String value) {
        String normalized = value.trim();
        if (normalized.endsWith("%")) {
            return Double.parseDouble(normalized.substring(0, normalized.length() - 1).trim()) / 100.0D;
        }
        return Double.parseDouble(normalized);
    }

    private static long mix(long value) {
        value ^= value >>> 33;
        value *= 0xff51afd7ed558ccdl;
        value ^= value >>> 33;
        value *= 0xc4ceb9fe1a85ec53l;
        return value ^ value >>> 33;
    }

    private static double unit(long value) {
        return (value >>> 11) * 0x1.0p-53;
    }
}
