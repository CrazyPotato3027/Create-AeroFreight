// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.reward;

import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.application.reward.ModPresence;
import cn.blockforge.generated.createareofreight.api.reward.RewardPoolSource;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** 森罗物语：酒馆安装后追加的农产与普通品质酒类奖励。 */
public final class KaleidoscopeTavernRewardPoolSource implements RewardPoolSource {
    public static final String MOD_ID = "kaleidoscope_tavern";
    private static final Map<String, List<RewardEntry>> POOLS = Map.of(
            "农产", List.of(new RewardEntry("kaleidoscope_tavern:grape", 1.2D),
                    new RewardEntry("kaleidoscope_tavern:green_grape", 0.8D),
                    new RewardEntry("kaleidoscope_tavern:ice_grape", 0.4D),
                    new RewardEntry("kaleidoscope_tavern:gold_grape", 0.25D)),
            "酒水", List.of(new RewardEntry("kaleidoscope_tavern:wine", 0.8D),
                    new RewardEntry("kaleidoscope_tavern:champagne", 0.5D),
                    new RewardEntry("kaleidoscope_tavern:brandy", 0.5D),
                    new RewardEntry("kaleidoscope_tavern:vodka", 0.5D),
                    new RewardEntry("kaleidoscope_tavern:whiskey", 0.5D),
                    new RewardEntry("kaleidoscope_tavern:rum", 0.4D),
                    new RewardEntry("kaleidoscope_tavern:honey_wine", 0.35D),
                    new RewardEntry("kaleidoscope_tavern:ice_wine", 0.3D),
                    new RewardEntry("kaleidoscope_tavern:sakura_wine", 0.25D)));

    private final ModPresence mods;

    public KaleidoscopeTavernRewardPoolSource(ModPresence mods) {
        this.mods = mods;
    }

    @Override
    public String id() {
        return "create_aerofreight:kaleidoscope_tavern";
    }

    @Override
    public boolean isAvailable() {
        return mods.isLoaded(MOD_ID);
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
