// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.reward;

import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.api.reward.RewardPoolSource;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Minecraft、Create 与航空学前置提供的基础奖励池。 */
public final class BuiltinRewardPoolSource implements RewardPoolSource {
    private static final String DEFAULT_POOL = "default";
    private static final Map<String, List<RewardEntry>> POOLS;

    static {
        Map<String, List<RewardEntry>> pools = new LinkedHashMap<>();
        pools.put("农产", List.of(new RewardEntry("minecraft:wheat", 3.0D),
                new RewardEntry("minecraft:apple", 0.8D),
                new RewardEntry("minecraft:carrot", 2.5D),
                new RewardEntry("minecraft:potato", 2.5D),
                new RewardEntry("minecraft:poisonous_potato", 0.1D),
                new RewardEntry("minecraft:melon", 0.5D),
                new RewardEntry("minecraft:pumpkin", 0.5D),
                new RewardEntry("minecraft:cocoa_beans", 1.0D),
                new RewardEntry("minecraft:sugar_cane", 1.5D),
                new RewardEntry("minecraft:beetroot", 1.0D),
                new RewardEntry("minecraft:cactus", 0.5D),
                new RewardEntry("minecraft:pitcher_pod", 0.1D),
                new RewardEntry("minecraft:torchflower_seeds", 0.1D),
                new RewardEntry("minecraft:brown_mushroom", 0.5D),
                new RewardEntry("minecraft:red_mushroom", 0.5D),
                new RewardEntry("minecraft:kelp", 1.5D)));
        pools.put("畜产", List.of(new RewardEntry("minecraft:beef", 2.0D),
                new RewardEntry("minecraft:chicken", 2.0D),
                new RewardEntry("minecraft:rabbit", 2.0D),
                new RewardEntry("minecraft:mutton", 2.0D),
                new RewardEntry("minecraft:porkchop", 2.0D),
                new RewardEntry("minecraft:egg", 1.5D),
                new RewardEntry("minecraft:leather", 1.0D),
                new RewardEntry("minecraft:bone", 1.0D),
                new RewardEntry("minecraft:feather", 0.2D),
                new RewardEntry("minecraft:turtle_scute", 0.1D),
                new RewardEntry("minecraft:white_wool", 1.0D)));
        pools.put("矿物", List.of(new RewardEntry("minecraft:raw_iron", 1.0D),
                new RewardEntry("minecraft:raw_copper", 1.0D), new RewardEntry("minecraft:coal", 1.0D),
                new RewardEntry("minecraft:lapis_lazuli", 0.7D), new RewardEntry("minecraft:redstone", 0.7D),
                new RewardEntry("minecraft:raw_gold", 0.7D),
                new RewardEntry("create:raw_zinc", 0.7D)));
        pools.put("建材", List.of(new RewardEntry("minecraft:bricks", 2.0D),
                new RewardEntry("minecraft:glass", 2.0D),
                new RewardEntry("minecraft:pearlescent_froglight", 2.0D),
                new RewardEntry("minecraft:verdant_froglight", 2.0D),
                new RewardEntry("minecraft:ochre_froglight", 2.0D),
                new RewardEntry("minecraft:terracotta", 2.0D),
                new RewardEntry("minecraft:sea_lantern", 2.0D),
                new RewardEntry("minecraft:prismarine", 2.0D),
                new RewardEntry("minecraft:prismarine_bricks", 2.0D),
                new RewardEntry("minecraft:andesite", 2.0D),
                new RewardEntry("minecraft:diorite", 2.0D),
                new RewardEntry("minecraft:granite", 2.0D),
                new RewardEntry("minecraft:tuff", 2.0D),
                new RewardEntry("create:ochrum", 2.0D),
                new RewardEntry("create:asurine", 2.0D),
                new RewardEntry("create:crimsite", 2.0D),
                new RewardEntry("create:veridium", 2.0D),
                new RewardEntry("minecraft:calcite", 2.0D),
                new RewardEntry("create:limestone", 2.0D)));
        pools.put("下界", List.of(new RewardEntry("minecraft:quartz", 1.0D),
                new RewardEntry("minecraft:glowstone_dust", 1.0D), new RewardEntry("minecraft:blaze_powder", 0.8D),
                new RewardEntry("minecraft:crying_obsidian", 0.5D),
                new RewardEntry("minecraft:obsidian", 0.8D),
                new RewardEntry("minecraft:gilded_blackstone", 0.2D),
                new RewardEntry("minecraft:shroomlight", 0.5D),
                new RewardEntry("minecraft:nether_wart", 0.5D),
                new RewardEntry("minecraft:gold_ingot", 0.5D),
                new RewardEntry("minecraft:gunpowder", 0.5D)));
        pools.put("末地", List.of(new RewardEntry("minecraft:chorus_fruit", 1.0D),
                new RewardEntry("minecraft:ender_pearl", 0.8D), new RewardEntry("minecraft:purpur_block", 0.8D),
                new RewardEntry("minecraft:shulker_shell", 0.1D),
                new RewardEntry("minecraft:obsidian", 0.5D)));
        pools.put("机械", List.of(new RewardEntry("create:andesite_alloy", 1.5D),
                new RewardEntry("create:brass_ingot", 0.6D),
                new RewardEntry("simulated:gyroscopic_mechanism", 0.1D),
                new RewardEntry("simulated:engine_assembly", 0.1D),
                new RewardEntry("create:blaze_burner", 0.1D),
                new RewardEntry("create:steam_engine", 0.2D),
                new RewardEntry("create:precision_mechanism", 0.2D),
                new RewardEntry("create:electron_tube", 0.2D)));
        pools.put("熟食", List.of(new RewardEntry("minecraft:cooked_beef", 1.0D),
                new RewardEntry("minecraft:cooked_chicken", 1.0D), new RewardEntry("minecraft:bread", 1.0D),
                new RewardEntry("minecraft:pumpkin_pie", 0.8D),
                new RewardEntry("create:honeyed_apple", 0.8D),
                new RewardEntry("create:chocolate_glazed_berries", 1.0D),
                new RewardEntry("create:sweet_roll", 1.2D),
                new RewardEntry("create:bar_of_chocolate", 1.0D),
                new RewardEntry("minecraft:cooked_porkchop", 1.0D),
                new RewardEntry("minecraft:cooked_mutton", 1.0D),
                new RewardEntry("minecraft:cooked_rabbit", 1.0D),
                new RewardEntry("minecraft:cooked_cod", 1.0D),
                new RewardEntry("minecraft:cooked_salmon", 1.0D),
                new RewardEntry("minecraft:golden_carrot", 0.5D),
                new RewardEntry("minecraft:golden_apple", 0.2D)));
        pools.put("酒水", List.of(new RewardEntry("minecraft:honey_bottle", 1.0D),
                new RewardEntry("minecraft:glow_berries", 1.0D),
                new RewardEntry("minecraft:sweet_berries", 1.0D),
                new RewardEntry("create:builders_tea", 1.0D),
                new RewardEntry("minecraft:enchanted_golden_apple", 0.05D)));
        pools.put("稀有", List.of(new RewardEntry("minecraft:enchanted_book", 0.7D, 0.05D),
                new RewardEntry("minecraft:diamond", 1.0D), new RewardEntry("minecraft:heart_of_the_sea", 0.35D),
                new RewardEntry("minecraft:sniffer_egg", 0.12D),
                new RewardEntry("minecraft:netherite_scrap", 0.01D),
                new RewardEntry("minecraft:amethyst_shard", 1.0D),
                new RewardEntry("minecraft:emerald", 1.0D),
                new RewardEntry("minecraft:nautilus_shell", 0.5D),
                new RewardEntry("minecraft:shulker_shell", 0.25D),
                new RewardEntry("aeronautics:levitite", 0.5D),
                new RewardEntry("aeronautics:pearlescent_levitite", 0.5D)));
        pools.put(DEFAULT_POOL, List.of(new RewardEntry("minecraft:iron_nugget", 1.0D)));
        POOLS = Collections.unmodifiableMap(pools);
    }

    @Override
    public String id() {
        return "create_aerofreight:builtin";
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public Set<String> cargoTypes() {
        return POOLS.keySet();
    }

    @Override
    public List<RewardEntry> rewardsFor(String cargoType) {
        return POOLS.getOrDefault(cargoType, List.of());
    }
}
