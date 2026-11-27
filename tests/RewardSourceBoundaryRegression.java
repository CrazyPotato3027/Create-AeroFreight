// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;

// Run with JDK 21: java tests/RewardSourceBoundaryRegression.java .
/** 验证配置解析与默认奖励来源、可选模组探测之间的边界。 */
public final class RewardSourceBoundaryRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String config = read(root, "FreightRewardsConfig.java");
        String files = read(root, "infrastructure/config/RewardPoolFileConfig.java");
        String source = read(root, "api/reward/RewardPoolSource.java");
        String entry = read(root, "api/reward/RewardEntry.java");
        String registryContract = read(root, "application/reward/RewardPoolRegistry.java");
        String registry = read(root, "application/reward/DefaultRewardPoolRegistry.java");
        String modPresence = read(root, "application/reward/ModPresence.java");
        String neoForgePresence = read(root, "infrastructure/neoforge/NeoForgeModPresence.java");
        String services = read(root, "bootstrap/RewardServices.java");
        String farmers = read(root, "compat/reward/FarmersDelightRewardPoolSource.java");
        String tavern = read(root, "compat/reward/KaleidoscopeTavernRewardPoolSource.java");

        require(source.contains("interface RewardPoolSource")
                        && source.contains("boolean isAvailable()")
                        && source.contains("rewardsFor(String cargoType)"),
                "reward sources must expose availability and per-cargo rewards");
        require(entry.contains("record RewardEntry")
                        && entry.contains("ResourceLocation.parse(itemId)")
                        && entry.contains("chanceWeight <= 0.0D")
                        && entry.contains("quantityWeight <= 0.0D")
                        && entry.contains("this(itemId, weight, weight, false, 0, \"\")")
                        && entry.contains("fixedCount < 0 || fixedCount > MAX_FIXED_COUNT"),
                "public reward entries must reject malformed item IDs and non-positive weights");
        require(registryContract.contains("void register(RewardPoolSource source)")
                        && registryContract.contains("poolFor(String cargoType)"),
                "reward pool registry must provide a public extension contract");
        require(registry.contains("CopyOnWriteArrayList")
                        && registry.contains("cache.clear()")
                        && registry.contains("return merge(DEFAULT_POOL)"),
                "registry must support safe registration, cache invalidation and unknown-type fallback");

        require(config.contains("RewardPoolFileConfig.current().pools()")
                        && files.contains("RewardServices.pools().poolFor(id)")
                        && files.contains("RewardServices.pools().cargoTypes()")
                        && !config.contains("ModList.get()")
                        && !config.contains("FARMERS_DELIGHT_POOLS")
                        && !config.contains("KALEIDOSCOPE_TAVERN_POOLS"),
                "config parser must delegate defaults and optional integrations to the registry");
        require(modPresence.contains("interface ModPresence")
                        && neoForgePresence.contains("implements ModPresence")
                        && neoForgePresence.contains("ModList.get().isLoaded(modId)"),
                "optional mod lookup must be isolated behind an application port");

        require(services.contains("RewardPoolRegistry POOLS")
                        && services.contains("pools.register(new BuiltinRewardPoolSource())")
                        && services.contains("pools.register(new FarmersDelightRewardPoolSource(mods))")
                        && services.contains("pools.register(new KaleidoscopeTavernRewardPoolSource(mods))"),
                "composition root must register built-in and both current compatibility sources");
        require(farmers.contains("implements RewardPoolSource")
                        && farmers.contains("mods.isLoaded(MOD_ID)")
                        && tavern.contains("implements RewardPoolSource")
                        && tavern.contains("mods.isLoaded(MOD_ID)"),
                "compatibility pools must depend on the mod-presence abstraction");

        System.out.println("奖励来源边界回归通过：配置、注册表、内置池和可选模组来源已分离。");
    }

    private static String read(Path root, String relative) throws Exception {
        return Files.readString(root.resolve(PACKAGE_PATH + relative));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
