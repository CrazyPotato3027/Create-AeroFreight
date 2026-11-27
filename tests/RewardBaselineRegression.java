// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

// Run with JDK 21: java tests/RewardBaselineRegression.java .
/** 固定当前内置奖励、可选模组增量和特殊物品处理契约。 */
public final class RewardBaselineRegression {
    private static final String PACKAGE_PATH = "src/main/java/cn/blockforge/generated/createareofreight/";

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String config = Files.readString(root.resolve(PACKAGE_PATH + "FreightRewardsConfig.java"));
        String files = Files.readString(root.resolve(PACKAGE_PATH
                + "infrastructure/config/RewardPoolFileConfig.java"));
        String rewards = Files.readString(root.resolve(PACKAGE_PATH + "FreightRewards.java"));
        String rewardEntry = Files.readString(root.resolve(PACKAGE_PATH + "api/reward/RewardEntry.java"));
        String bookCustomizer = Files.readString(root.resolve(
                PACKAGE_PATH + "compat/reward/EnchantedBookRewardCustomizer.java"));
        String tavernCustomizer = Files.readString(root.resolve(
                PACKAGE_PATH + "compat/reward/KaleidoscopeTavernRewardCustomizer.java"));
        String builtin = Files.readString(root.resolve(
                PACKAGE_PATH + "compat/reward/BuiltinRewardPoolSource.java"));
        String farmers = Files.readString(root.resolve(
                PACKAGE_PATH + "compat/reward/FarmersDelightRewardPoolSource.java"));
        String tavern = Files.readString(root.resolve(
                PACKAGE_PATH + "compat/reward/KaleidoscopeTavernRewardPoolSource.java"));

        require(builtin.contains("new RewardEntry(\"create:andesite_alloy\", 1.5D)")
                        && builtin.contains("new RewardEntry(\"simulated:gyroscopic_mechanism\", 0.1D)")
                        && builtin.contains("new RewardEntry(\"simulated:engine_assembly\", 0.1D)"),
                "mechanical reward weights must retain the configured baseline");
        require(builtin.contains("new RewardEntry(\"minecraft:shulker_shell\", 0.1D)")
                        && builtin.contains("new RewardEntry(\"minecraft:shulker_shell\", 0.25D)"),
                "end and rare cargo must keep their distinct shulker-shell weights");
        require(builtin.contains("new RewardEntry(\"aeronautics:levitite\", 0.5D)")
                        && builtin.contains("new RewardEntry(\"aeronautics:pearlescent_levitite\", 0.5D)"),
                "rare cargo must retain both Aeronautics crystals");
        require(builtin.contains("new RewardEntry(\"minecraft:enchanted_book\", 0.7D, 0.05D)"),
                "rare enchanted books must keep chance weight 0.7 and quantity weight 0.05");
        require(!builtin.contains("minecraft:nether_star")
                        && !builtin.contains("minecraft:suspicious_stew")
                        && !builtin.contains("create:cogwheel")
                        && !builtin.contains("create:shaft"),
                "removed rewards must not return to active built-in pools");

        require(farmers.contains("MOD_ID = \"farmersdelight\"")
                        && farmers.contains("farmersdelight:milk_bottle")
                        && farmers.contains("farmersdelight:beef_stew"),
                "Farmer's Delight compatibility pools must remain registered");
        require(tavern.contains("MOD_ID = \"kaleidoscope_tavern\"")
                        && tavern.contains("kaleidoscope_tavern:wine")
                        && tavern.contains("mods.isLoaded(MOD_ID)"),
                "Tavern rewards must remain optional and gated by its mod id");
        require(!tavern.contains("kaleidoscope_tavern:watermelon_juice")
                        && !tavern.contains("kaleidoscope_tavern:grape_juice")
                        && !tavern.contains("kaleidoscope_tavern:green_grape_juice")
                        && !tavern.contains("kaleidoscope_tavern:sweet_berries_juice")
                        && !tavern.contains("kaleidoscope_tavern:glow_berries_juice"),
                "removed Tavern juices must stay out of compatibility defaults");
        require(config.contains("RewardPoolFileConfig.current().pools()")
                        && files.contains("prepareDefaultsAndMigrate()")
                        && files.contains("defaultPools()")
                        && config.contains("values.guaranteed(), values.fixedCount()")
                        && config.contains(";guaranteed=true")
                        && config.contains(";fixed="),
                "independent reward files and legacy migration must keep built-in rewards updateable");
        require(rewards.contains("WeightedSelector.select(pool, RewardEntry::chanceWeight")
                        && rewards.contains("scaledCount * specialty.quantityWeight()")
                        && rewards.contains("filter(RewardEntry::guaranteed)")
                        && rewards.contains("specialty.hasFixedCount() ? specialty.fixedCount()")
                        && !rewards.contains("RewardEntry::amount"),
                "special reward selection, guaranteed entries and fixed quantities must remain independent");
        require(rewardEntry.contains("boolean guaranteed, int fixedCount")
                        && rewardEntry.contains("MAX_FIXED_COUNT = 4_096")
                        && rewardEntry.contains("public boolean hasFixedCount()"),
                "public reward entries must retain their guaranteed and bounded fixed-count contract");

        var amounts = Pattern.compile("new RewardEntry\\(\"[^\"]+\", ([0-9.]+)D\\)")
                .matcher(builtin + farmers + tavern);
        int entryCount = 0;
        while (amounts.find()) {
            double value = Double.parseDouble(amounts.group(1));
            require(Double.isFinite(value) && value > 0.0D, "reward weights must be positive and finite");
            entryCount++;
        }
        require(entryCount >= 100, "reward baseline unexpectedly lost a large part of its entries");

        require(tavernCustomizer.contains("private static final int COMMON_BREW_LEVEL = 3")
                        && tavernCustomizer.contains("stack.set(brewLevel, COMMON_BREW_LEVEL)"),
                "Tavern reward drinks must keep common quality metadata");
        String[] enchantments = {"MENDING", "UNBREAKING", "LOOTING", "FORTUNE", "EFFICIENCY", "PROTECTION",
                "POWER", "INFINITY", "SHARPNESS", "LURE", "LUCK_OF_THE_SEA", "SILK_TOUCH"};
        for (String enchantment : enchantments) {
            require(bookCustomizer.contains("Enchantments." + enchantment),
                    "missing enchanted-book option: " + enchantment);
        }
        System.out.println("奖励基线回归通过：内置奖池、可选兼容、普通品质和随机附魔均保持有效。");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
