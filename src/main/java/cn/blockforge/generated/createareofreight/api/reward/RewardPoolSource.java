// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.reward;

import java.util.List;
import java.util.Set;

/** 一组可独立启用并按货物类型合并的默认奖励。 */
public interface RewardPoolSource {
    String id();

    boolean isAvailable();

    Set<String> cargoTypes();

    List<RewardEntry> rewardsFor(String cargoType);
}
