// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.config;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.stateFailure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.ioFailure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.detail;

import cn.blockforge.generated.createareofreight.FreightRewardsConfig;
import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 独立奖励池文件目录；每个 TOML 文件声明一个通用池或特殊奖励池。 */
public final class RewardPoolFileConfig {
    public static final String DIRECTORY = "rewards";
    public static final String GENERAL_ID = "general";

    public record Snapshot(List<String> generalRaw, List<RewardEntry> general,
                           Map<String, List<String>> poolRaw,
                           Map<String, List<RewardEntry>> pools,
                           Map<String, String> poolFiles, int fileCount) {
        public Snapshot {
            generalRaw = List.copyOf(generalRaw);
            general = List.copyOf(general);
            poolRaw = immutableLists(poolRaw);
            pools = immutableLists(pools);
            poolFiles = Map.copyOf(poolFiles);
        }

        private static <T> Map<String, List<T>> immutableLists(Map<String, List<T>> source) {
            Map<String, List<T>> copy = new LinkedHashMap<>();
            source.forEach((key, value) -> copy.put(key, List.copyOf(value)));
            return Map.copyOf(copy);
        }
    }

    private static volatile Snapshot snapshot;

    private RewardPoolFileConfig() {}

    public static synchronized void prepareDefaultsAndMigrate() {
        Path directory = directory();
        try {
            Files.createDirectories(directory);
            try (var stream = Files.list(directory)) {
                if (stream.anyMatch(RewardPoolFileConfig::isToml)) {
                    snapshot = parseDirectory(directory);
                    return;
                }
            }

            Path legacy = legacyPath();
            List<String> generalRaw = List.of("minecraft:emerald=0.4", "minecraft:experience_bottle=0.2");
            List<String> specialRaw = List.of();
            if (legacy != null) {
                CommentedConfig parsed = parseFile(legacy);
                generalRaw = stringList(parsed.get("generalRewards"));
                specialRaw = stringList(parsed.get("specialRewards"));
                if (generalRaw.isEmpty()) {
                    generalRaw = List.of("minecraft:emerald=0.4", "minecraft:experience_bottle=0.2");
                }
            }

            writePoolFile(directory.resolve("general.toml"), GENERAL_ID, true, generalRaw);
            Map<String, List<String>> grouped = groupLegacySpecial(specialRaw);
            if (grouped.isEmpty()) grouped = defaultPools();
            for (Map.Entry<String, List<String>> entry : grouped.entrySet()) {
                writePoolFile(directory.resolve(fileNameFor(entry.getKey())), entry.getKey(), false, entry.getValue());
            }
            if (legacy != null && Files.isRegularFile(legacy)) {
                Path backup = legacy.resolveSibling(legacy.getFileName() + ".migrated.bak");
                int suffix = 1;
                while (Files.exists(backup)) {
                    backup = legacy.resolveSibling(legacy.getFileName() + ".migrated-" + suffix++ + ".bak");
                }
                Files.move(legacy, backup);
            }
            snapshot = parseDirectory(directory);
        } catch (IOException exception) {
            throw stateFailure(text("message.create_aerofreight.validation.pool_directory_prepare", "无法准备奖励池配置目录: %s", directory), exception);
        }
    }

    public static Snapshot current() {
        Snapshot current = snapshot;
        if (current == null) {
            synchronized (RewardPoolFileConfig.class) {
                if (snapshot == null) prepareDefaultsAndMigrate();
                current = snapshot;
            }
        }
        return current;
    }

    public static Snapshot prepareReload() throws IOException {
        return parseDirectory(directory());
    }

    public static void apply(Snapshot prepared) {
        snapshot = prepared;
    }

    public static Path directory() {
        return FMLPaths.CONFIGDIR.get().resolve(ModConfigs.CONFIG_DIRECTORY).resolve(DIRECTORY).normalize();
    }

    public static List<String> flattenedSpecialRaw() {
        List<String> result = new ArrayList<>();
        current().poolRaw().forEach((pool, rewards) -> rewards.forEach(reward -> result.add(pool + ":" + reward)));
        return List.copyOf(result);
    }

    public static List<String> poolIds() {
        return List.copyOf(current().pools().keySet());
    }

    public static String serialize(String id, boolean general, List<String> rewards) {
        StringBuilder text = new StringBuilder();
        text.append("# Create Aero Freight 奖励池。修改后使用 /create_aerofreight reload_config 热加载。\n");
        text.append("# kind=general 表示每个订单都会获得；kind=pool 表示按几率权重抽取。\n");
        text.append("# 奖励池条目可追加 ;guaranteed=true 固定出现，追加 ;fixed=数量 使用固定数量。\n");
        text.append("# 追加 ;preset=namespace:id 可应用由公共 API 或 KubeJS 注册的数据组件预设。\n");
        text.append("id = \"").append(escape(id)).append("\"\n");
        text.append("kind = \"").append(general ? "general" : "pool").append("\"\n");
        text.append("rewards = [\n");
        for (String reward : rewards) text.append("    \"").append(escape(reward)).append("\",\n");
        text.append("]\n");
        return text.toString();
    }

    public static String fileNameFor(String id) {
        return switch (id) {
            case "农产" -> "agriculture.toml";
            case "畜产" -> "animal_products.toml";
            case "矿物" -> "minerals.toml";
            case "建材" -> "building_materials.toml";
            case "下界" -> "nether.toml";
            case "末地" -> "end.toml";
            case "机械" -> "machinery.toml";
            case "熟食" -> "prepared_food.toml";
            case "酒水" -> "drinks.toml";
            case "稀有" -> "rare.toml";
            case "default" -> "default.toml";
            default -> "pool-" + UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8))
                    .toString().replace("-", "").substring(0, 12).toLowerCase(Locale.ROOT) + ".toml";
        };
    }

    private static Snapshot parseDirectory(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) throw ioFailure(text("message.create_aerofreight.validation.pool_directory_missing", "找不到奖励池目录：%s", directory));
        List<Path> files;
        try (var stream = Files.list(directory)) {
            files = stream.filter(RewardPoolFileConfig::isToml)
                    .sorted(Comparator.comparing(path -> path.getFileName().toString())).toList();
        }
        if (files.isEmpty()) throw ioFailure(text("message.create_aerofreight.validation.pool_files_missing", "rewards 文件夹中没有奖励池配置文件"));

        List<String> generalRaw = new ArrayList<>();
        List<RewardEntry> general = new ArrayList<>();
        Map<String, List<String>> poolRaw = new LinkedHashMap<>();
        Map<String, List<RewardEntry>> pools = new LinkedHashMap<>();
        Map<String, String> poolFiles = new LinkedHashMap<>();
        boolean hasGeneral = false;
        for (Path file : files) {
            CommentedConfig config = parseFile(file);
            String id = String.valueOf(config.getOrElse("id", "")).trim();
            String kind = String.valueOf(config.getOrElse("kind", "pool")).trim().toLowerCase(Locale.ROOT);
            List<String> raw = stringList(config.get("rewards"));
            if (id.isEmpty()) throw ioFailure(text("message.create_aerofreight.validation.pool_id_missing", "%s 缺少 id", file.getFileName()));
            if (raw.isEmpty()) throw ioFailure(text("message.create_aerofreight.validation.pool_rewards_empty", "%s 的 rewards 不能为空", file.getFileName()));
            if ("general".equals(kind)) {
                if (hasGeneral) throw ioFailure(text("message.create_aerofreight.validation.pool_general_duplicate", "只能存在一个 kind=general 的奖励文件"));
                hasGeneral = true;
                for (String value : raw) {
                    RewardEntry parsed = FreightRewardsConfig.parseGeneralEntry(value);
                    if (parsed == null) throw ioFailure(text("message.create_aerofreight.validation.pool_general_format", "%s 中的通用奖励格式无效：%s", file.getFileName(), value));
                    generalRaw.add(value);
                    general.add(parsed);
                }
            } else if ("pool".equals(kind)) {
                if (poolRaw.containsKey(id)) throw ioFailure(text("message.create_aerofreight.validation.pool_id_duplicate", "奖励池 id 重复：%s", id));
                List<RewardEntry> entries = new ArrayList<>();
                for (String value : raw) {
                    RewardEntry parsed = FreightRewardsConfig.parsePoolEntry(value);
                    if (parsed == null) throw ioFailure(text("message.create_aerofreight.validation.pool_reward_format", "%s 中的奖励格式无效：%s", file.getFileName(), value));
                    entries.add(parsed);
                }
                poolRaw.put(id, raw);
                pools.put(id, entries);
                poolFiles.put(id, file.getFileName().toString());
            } else {
                throw ioFailure(text("message.create_aerofreight.validation.pool_kind", "%s 的 kind 只能是 general 或 pool", file.getFileName()));
            }
        }
        if (!hasGeneral) throw ioFailure(text("message.create_aerofreight.validation.pool_general_missing", "缺少 kind=general 的通用奖励文件"));
        return new Snapshot(generalRaw, general, poolRaw, pools, poolFiles, files.size());
    }

    private static CommentedConfig parseFile(Path path) throws IOException {
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return new TomlParser().parse(reader);
        } catch (RuntimeException exception) {
            throw ioFailure(text("message.create_aerofreight.validation.file_parse", "无法解析 %s：%s", path.getFileName(), detail(exception)), exception);
        }
    }

    private static List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) return List.of();
        return list.stream().filter(String.class::isInstance).map(String.class::cast).map(String::trim)
                .filter(text -> !text.isEmpty()).toList();
    }

    private static Map<String, List<String>> groupLegacySpecial(List<String> raw) {
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (String value : raw) {
            Map.Entry<String, RewardEntry> parsed = FreightRewardsConfig.parseSpecialEntry(value);
            if (parsed == null) continue;
            int colon = value.indexOf(':');
            grouped.computeIfAbsent(parsed.getKey(), key -> new ArrayList<>()).add(value.substring(colon + 1));
        }
        return grouped;
    }

    private static Map<String, List<String>> defaultPools() {
        Map<String, List<String>> result = new LinkedHashMap<>();
        Set<String> ids = new LinkedHashSet<>(RewardServices.pools().cargoTypes());
        ids.add("default");
        for (String id : ids) {
            List<String> values = RewardServices.pools().poolFor(id).stream()
                    .map(FreightRewardsConfig::serializePoolEntry)
                    .toList();
            if (!values.isEmpty()) result.put(id, values);
        }
        return result;
    }

    private static Path legacyPath() {
        Path root = FMLPaths.CONFIGDIR.get();
        Path shared = root.resolve(ModConfigs.CONFIG_DIRECTORY);
        for (Path candidate : List.of(
                shared.resolve("orders").resolve("create_aerofreight-orders-common.toml"),
                shared.resolve("create_aerofreight-orders-common.toml"),
                root.resolve("create_aerofreight-orders-common.toml"))) {
            if (Files.isRegularFile(candidate)) return candidate;
        }
        return null;
    }

    private static void writePoolFile(Path path, String id, boolean general, List<String> rewards) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, serialize(id, general, rewards), StandardCharsets.UTF_8);
    }

    private static boolean isToml(Path path) {
        return Files.isRegularFile(path) && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".toml");
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
