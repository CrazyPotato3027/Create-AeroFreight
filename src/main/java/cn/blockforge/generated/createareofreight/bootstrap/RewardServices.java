// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.bootstrap;

import cn.blockforge.generated.createareofreight.application.reward.DefaultRewardPoolRegistry;
import cn.blockforge.generated.createareofreight.application.reward.ModPresence;
import cn.blockforge.generated.createareofreight.application.reward.RewardPoolRegistry;
import cn.blockforge.generated.createareofreight.application.reward.RewardStackFactory;
import cn.blockforge.generated.createareofreight.application.reward.DefaultRewardStackPresetRegistry;
import cn.blockforge.generated.createareofreight.application.reward.RewardStackPresetRegistry;
import cn.blockforge.generated.createareofreight.compat.reward.BuiltinRewardPoolSource;
import cn.blockforge.generated.createareofreight.compat.reward.EnchantedBookRewardCustomizer;
import cn.blockforge.generated.createareofreight.compat.reward.FarmersDelightRewardPoolSource;
import cn.blockforge.generated.createareofreight.compat.reward.KaleidoscopeTavernRewardCustomizer;
import cn.blockforge.generated.createareofreight.compat.reward.KaleidoscopeTavernRewardPoolSource;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.DefaultRewardStackFactory;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.NeoForgeModPresence;

/** 默认奖励来源的组合入口；后续兼容模块只需注册新的 RewardPoolSource。 */
public final class RewardServices {
    private static final RewardPoolRegistry POOLS = createPools();
    private static final DefaultRewardStackPresetRegistry PRESETS = new DefaultRewardStackPresetRegistry();
    private static final RewardStackFactory STACKS = createStacks();

    private RewardServices() {}

    public static RewardPoolRegistry pools() {
        return POOLS;
    }

    public static RewardStackFactory stacks() {
        return STACKS;
    }

    public static RewardStackPresetRegistry presets() {
        return PRESETS;
    }

    public static DefaultRewardStackPresetRegistry filePresetRegistry() { return PRESETS; }

    public static void clearConfigurationCaches() {
        if (POOLS instanceof DefaultRewardPoolRegistry registry) registry.clearCache();
    }

    private static RewardPoolRegistry createPools() {
        ModPresence mods = new NeoForgeModPresence();
        RewardPoolRegistry pools = new DefaultRewardPoolRegistry();
        pools.register(new BuiltinRewardPoolSource());
        pools.register(new FarmersDelightRewardPoolSource(mods));
        pools.register(new KaleidoscopeTavernRewardPoolSource(mods));
        return pools;
    }

    private static RewardStackFactory createStacks() {
        RewardStackFactory stacks = new DefaultRewardStackFactory(PRESETS);
        stacks.register(new EnchantedBookRewardCustomizer());
        stacks.register(new KaleidoscopeTavernRewardCustomizer());
        return stacks;
    }
}
