// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.config;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 本模组独占的外部结构模板目录；不会注册到机械动力的蓝图目录或结构管理器。 */
public final class TemplateDirectories {
    public static final String CARGO_FOLDER = "cargos";
    public static final String MODIFIER_CARGO_FOLDER = "cargos/modifier";
    /** 按现有需求保留目录名 wildedispatchstaions，避免自动纠正后找不到用户文件。 */
    public static final String WILD_STATION_FOLDER = "structures/wildedispatchstaions";

    private static final Map<String, String> DEFAULT_CARGOS = new LinkedHashMap<>();
    private static final Map<String, String> DEFAULT_MODIFIER_CARGOS = new LinkedHashMap<>();
    /** 旧版 3x3x11 默认模板摘要；只替换未被玩家编辑过的配置副本。 */
    private static final String LEGACY_DOCKING_CARGO_HASH =
            "f60ccf1161e26f314e08a5f5ef34c2d1797b3ae3cec54ff985fb4060807b3a7b";
    /** 首版内置空心词条货柜的精确摘要；只迁移原样默认文件，不覆盖玩家编辑过的模板。 */
    private static final Map<String, String> LEGACY_HOLLOW_MODIFIER_HASHES = Map.ofEntries(
            Map.entry("d1_l1.nbt", "4a695c8090d175deb11493dfa61f4e21bf64a70fc942119fc6371b3f937aefef"),
            Map.entry("d1_l3.nbt", "7168cff0163173e25d40bc3a14c5d649574b0b02d3f97fada85d54371e6554d3"),
            Map.entry("d1_l5.nbt", "046876b475d5613179cbcee9d6e15271c03b71be9ebb6f526acf5bb5b20fda72"),
            Map.entry("d1_l11.nbt", "89dcf464fe0e7d4002305c85c008df78e0bd5c7ccec2b23742bfab50b2281bca"),
            Map.entry("d2_l1.nbt", "81e8331a63a8646e5f613ea28a6f438a1b190a6bde5ba8a11dd32d1ecbafc937"),
            Map.entry("d2_l3.nbt", "999bec9a685a0a25f15b6a9a30c9974a1f3777b2682f86c108d3c542adbfe99e"),
            Map.entry("d2_l5.nbt", "3a1ea817511ee26df265e55fd30c92db95189b0a2fe40795c3aec2808263a8cf"),
            Map.entry("d2_l11.nbt", "a13df22f9fcf0b6fe49ccb142350a6b333e38522edf67d0d10aa588afcdc2c7d"),
            Map.entry("d3_l1.nbt", "2c1110b47c52f5c77e4fdb02f0154f0b36a328b65aba23f25ef8cce006f5c71b"),
            Map.entry("d3_l3.nbt", "505aba10d897c0f840564dfc4bb8824762c5fd436e5b0238904cae3b9d4429b6"),
            Map.entry("d3_l5.nbt", "2da52cdb8e70f93a84af1fd86b097f7ccb1039ef533107b0590754a70bdc00df"),
            Map.entry("d3_l11.nbt", "db97c9abcf2e3b5ea0ea4d39c5045d4653a09f9c643870406b936fcb460c41c5"),
            Map.entry("d5_l1.nbt", "c0cabee4e1b020ccfa2b139c6144031a5082f95ac18d2c3f9f4f5a36084e8c91"),
            Map.entry("d5_l3.nbt", "bc43310d8c1cbf5ea29220ad78c94d3477716d807172d791ae3c884dbbe6a7e5"),
            Map.entry("d5_l5.nbt", "61777ce7afb179649c239cc1fc0564f1108961c25796f30658a56f8912e32388"),
            Map.entry("d5_l11.nbt", "2d6f937583175ca1770396a73670f9218ecb6b18661d9581c7dfa9ee37bbf478")
    );
    /** 第二版填充机械框架但尚未安装顶部货柜接口的默认模板摘要。 */
    private static final Map<String, String> LEGACY_FILLED_MODIFIER_HASHES = Map.ofEntries(
            Map.entry("d3_l5.nbt", "732c4fc3dc87c28e417d1cb80cde15361370dcedcec524c2d288ecf9a4c1d7c4"),
            Map.entry("d3_l11.nbt", "21612e8d03a91226fc08d34bdfd5fbed04908a401524d57d39ffb00a9bd2d6f8"),
            Map.entry("d5_l5.nbt", "50d081b9bc6cc1b2d54edb327c8ca28b8eecf3aac14407073decad9fc38c8592"),
            Map.entry("d5_l11.nbt", "4369c4f78a5bca8d1bf18c1e300721d4aa13735cb863c8df8e748ef096c22bfc")
    );

    static {
        DEFAULT_CARGOS.put("small.nbt", "/data/" + GeneratedMod.MOD_ID + "/structure/cargo/small.nbt");
        DEFAULT_CARGOS.put("medium.nbt", "/data/" + GeneratedMod.MOD_ID + "/structure/cargo/medium.nbt");
        DEFAULT_CARGOS.put("large.nbt", "/data/" + GeneratedMod.MOD_ID + "/structure/cargo/large.nbt");
        DEFAULT_CARGOS.put("docking.nbt", "/data/" + GeneratedMod.MOD_ID + "/structure/cargo/docking.nbt");
        for (int diameter : new int[]{1, 2, 3, 5}) {
            for (int length : new int[]{1, 3, 5, 11}) {
                String name = "d" + diameter + "_l" + length + ".nbt";
                DEFAULT_MODIFIER_CARGOS.put(name,
                        "/data/" + GeneratedMod.MOD_ID + "/structure/cargo/modifier/" + name);
            }
        }
    }

    private TemplateDirectories() {}

    public static Path root() {
        return FMLPaths.CONFIGDIR.get().resolve(ModConfigs.CONFIG_DIRECTORY);
    }

    public static Path cargos() {
        return root().resolve(CARGO_FOLDER);
    }

    public static Path wildStations() {
        return root().resolve(WILD_STATION_FOLDER);
    }

    public static Path modifierCargos() {
        return root().resolve(MODIFIER_CARGO_FOLDER);
    }

    public static String bundledCargoResource(Path path) {
        return DEFAULT_CARGOS.get(path.getFileName().toString().toLowerCase(java.util.Locale.ROOT));
    }

    public static void prepareDefaults() {
        try {
            Files.createDirectories(cargos());
            Files.createDirectories(modifierCargos());
            Files.createDirectories(wildStations());
            for (Map.Entry<String, String> entry : DEFAULT_CARGOS.entrySet()) {
                if ("docking.nbt".equals(entry.getKey())) {
                    copyBundledIfMissingOrLegacy(entry.getValue(), cargos().resolve(entry.getKey()),
                            LEGACY_DOCKING_CARGO_HASH);
                } else {
                    copyBundledIfMissing(entry.getValue(), cargos().resolve(entry.getKey()));
                }
            }
            for (Map.Entry<String, String> entry : DEFAULT_MODIFIER_CARGOS.entrySet()) {
                copyBundledIfMissingOrLegacy(entry.getValue(), modifierCargos().resolve(entry.getKey()),
                        migrationHashes(LEGACY_HOLLOW_MODIFIER_HASHES.get(entry.getKey()),
                                LEGACY_FILLED_MODIFIER_HASHES.get(entry.getKey())));
            }
            copyBundledIfMissing("/data/" + GeneratedMod.MOD_ID + "/structure/freight_station/default.nbt",
                    wildStations().resolve("default.nbt"));
        } catch (IOException exception) {
            throw new IllegalStateException("无法准备 CreateAeroFreight NBT 模板目录", exception);
        }
    }

    private static void copyBundledIfMissing(String resource, Path target) throws IOException {
        if (Files.isRegularFile(target)) return;
        try (InputStream input = TemplateDirectories.class.getResourceAsStream(resource)) {
            if (input == null) throw new IOException("缺少内置结构模板: " + resource);
            // InputStream 作为源时不支持 COPY_ATTRIBUTES；普通复制即可保留 NBT 内容。
            Files.copy(input, target);
        }
    }

    private static void copyBundledIfMissingOrLegacy(String resource, Path target, String legacyHash)
            throws IOException {
        copyBundledIfMissingOrLegacy(resource, target,
                legacyHash == null ? Set.of() : Set.of(legacyHash));
    }

    private static void copyBundledIfMissingOrLegacy(String resource, Path target, Set<String> legacyHashes)
            throws IOException {
        if (!Files.isRegularFile(target)) {
            copyBundledIfMissing(resource, target);
            return;
        }
        if (legacyHashes == null || !legacyHashes.contains(sha256(target))) return;
        try (InputStream input = TemplateDirectories.class.getResourceAsStream(resource)) {
            if (input == null) throw new IOException("缺少内置结构模板: " + resource);
            Files.copy(input, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static Set<String> migrationHashes(String... hashes) {
        java.util.HashSet<String> result = new java.util.HashSet<>();
        for (String hash : hashes) if (hash != null && !hash.isBlank()) result.add(hash);
        return Set.copyOf(result);
    }

    private static String sha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192];
                for (int read; (read = input.read(buffer)) >= 0; ) digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("运行环境缺少 SHA-256", impossible);
        }
    }

    /** 只允许目录内的简单文件名，阻止配置通过 .. 或绝对路径越出专用目录。 */
    public static Path resolveNbt(Path directory, String configuredName) {
        String name = configuredName == null ? "" : configuredName.trim().replace('\\', '/');
        if (name.isBlank() || name.contains("/") || name.equals(".") || name.equals("..")) return null;
        if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(".nbt")) name += ".nbt";
        Path result = directory.resolve(name).normalize();
        return result.getParent() != null && result.getParent().equals(directory.normalize()) ? result : null;
    }
}
