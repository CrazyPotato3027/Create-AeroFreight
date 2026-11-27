// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.reward;

import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.api.reward.RewardPoolSource;

import java.util.List;
import java.util.Set;

/** 默认奖励池扩展点；注册新来源后会自动参与对应货物类型的合并。 */
public interface RewardPoolRegistry {
    void register(RewardPoolSource source);

    Set<String> cargoTypes();

    List<RewardEntry> poolFor(String cargoType);
}
