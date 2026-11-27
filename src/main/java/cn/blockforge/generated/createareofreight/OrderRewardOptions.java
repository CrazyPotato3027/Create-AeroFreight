// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.nbt.CompoundTag;

/** Reward choices fixed at creation and carried through acceptance and delivery. */
public record OrderRewardOptions(boolean generalEnabled, boolean specialEnabled, boolean experienceEnabled) {
    public static final OrderRewardOptions ALL = new OrderRewardOptions(true, true, true);
    private static final String SKIPPED_REWARDS = "SkippedRewards";
    private static final int GENERAL = 1;
    private static final int SPECIAL = 2;
    private static final int EXPERIENCE = 4;

    public boolean hasItemRewards() {
        return generalEnabled || specialEnabled;
    }

    void save(CompoundTag tag) {
        int skipped = (generalEnabled ? 0 : GENERAL) | (specialEnabled ? 0 : SPECIAL)
                | (experienceEnabled ? 0 : EXPERIENCE);
        if (skipped != 0) tag.putInt(SKIPPED_REWARDS, skipped);
    }

    static OrderRewardOptions load(CompoundTag tag) {
        int skipped = tag.getInt(SKIPPED_REWARDS);
        return skipped == 0 ? ALL : new OrderRewardOptions((skipped & GENERAL) == 0,
                (skipped & SPECIAL) == 0, (skipped & EXPERIENCE) == 0);
    }
}
