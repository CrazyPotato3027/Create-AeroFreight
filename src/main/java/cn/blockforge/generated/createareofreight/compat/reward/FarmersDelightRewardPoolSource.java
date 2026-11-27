// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.reward;

import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.application.reward.ModPresence;
import cn.blockforge.generated.createareofreight.api.reward.RewardPoolSource;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** 农夫乐事安装后追加的货物奖励。 */
public final class FarmersDelightRewardPoolSource implements RewardPoolSource {
    public static final String MOD_ID = "farmersdelight";
    private static final Map<String, List<RewardEntry>> POOLS = Map.of(
            "农产", List.of(new RewardEntry("farmersdelight:cabbage", 1.5D),
                    new RewardEntry("farmersdelight:onion", 1.5D),
                    new RewardEntry("farmersdelight:tomato", 1.5D),
                    new RewardEntry("farmersdelight:rice", 1.5D)),
            "畜产", List.of(new RewardEntry("farmersdelight:milk_bottle", 1.0D),
                    new RewardEntry("farmersdelight:ham", 0.5D)),
            "熟食", List.of(new RewardEntry("farmersdelight:beef_stew", 0.6D),
                    new RewardEntry("farmersdelight:chicken_soup", 0.6D),
                    new RewardEntry("farmersdelight:fish_stew", 0.6D),
                    new RewardEntry("farmersdelight:baked_cod_stew", 0.6D),
                    new RewardEntry("farmersdelight:vegetable_soup", 0.6D),
                    new RewardEntry("farmersdelight:pumpkin_soup", 0.6D),
                    new RewardEntry("farmersdelight:onion_soup", 0.6D),
                    new RewardEntry("farmersdelight:noodle_soup", 0.6D),
                    new RewardEntry("farmersdelight:fried_rice", 0.6D),
                    new RewardEntry("farmersdelight:mushroom_rice", 0.6D),
                    new RewardEntry("farmersdelight:vegetable_noodles", 0.6D),
                    new RewardEntry("farmersdelight:squid_ink_pasta", 0.6D),
                    new RewardEntry("farmersdelight:pasta_with_meatballs", 0.6D),
                    new RewardEntry("farmersdelight:pasta_with_mutton_chop", 0.6D),
                    new RewardEntry("farmersdelight:steak_and_potatoes", 0.6D),
                    new RewardEntry("farmersdelight:grilled_salmon", 0.6D),
                    new RewardEntry("farmersdelight:roasted_mutton_chops", 0.6D),
                    new RewardEntry("farmersdelight:ratatouille", 0.6D)),
            "酒水", List.of(new RewardEntry("farmersdelight:apple_cider", 1.0D),
                    new RewardEntry("farmersdelight:melon_juice", 1.0D),
                    new RewardEntry("farmersdelight:hot_cocoa", 0.8D)));

    private final ModPresence mods;

    public FarmersDelightRewardPoolSource(ModPresence mods) {
        this.mods = mods;
    }

    @Override
    public String id() {
        return "create_aerofreight:farmers_delight";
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
