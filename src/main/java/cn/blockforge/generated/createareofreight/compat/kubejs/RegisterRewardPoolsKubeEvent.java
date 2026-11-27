// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.api.reward.RewardPoolSource;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 在启动脚本中以数据形式建立奖励池来源，无需脚本实现 Java 接口。 */
public final class RegisterRewardPoolsKubeEvent implements KubeEvent {
    private final Map<String, RewardPoolBuilder> sources = new LinkedHashMap<>();

    public RewardPoolBuilder source(String sourceId) {
        ResourceLocation.parse(sourceId);
        return sources.computeIfAbsent(sourceId, RewardPoolBuilder::new);
    }

    void registerAll() {
        for (RewardPoolBuilder builder : sources.values()) {
            if (!builder.rewards.isEmpty()) CreateAeroFreightApi.registerRewardPoolSource(builder.build());
        }
    }

    public static final class RewardPoolBuilder {
        private final String id;
        private final Map<String, List<RewardEntry>> rewards = new LinkedHashMap<>();

        private RewardPoolBuilder(String id) {
            this.id = id;
        }

        public RewardPoolBuilder add(String cargoType, String itemId, double chanceWeight,
                                     double quantityWeight) {
            return add(cargoType, itemId, chanceWeight, quantityWeight, false, 0);
        }

        public RewardPoolBuilder add(String cargoType, String itemId, double chanceWeight,
                                     double quantityWeight, boolean guaranteed, int fixedCount) {
            return add(cargoType, itemId, chanceWeight, quantityWeight, guaranteed, fixedCount, "");
        }

        public RewardPoolBuilder add(String cargoType, String itemId, double chanceWeight,
                                     double quantityWeight, boolean guaranteed, int fixedCount,
                                     String presetId) {
            String type = normalizeCargoType(cargoType);
            rewards.computeIfAbsent(type, ignored -> new ArrayList<>()).add(
                    new RewardEntry(itemId, chanceWeight, quantityWeight, guaranteed, fixedCount, presetId));
            return this;
        }

        public RewardPoolBuilder addPreset(String cargoType, String presetId,
                                           double chanceWeight, double quantityWeight) {
            ResourceLocation id = ResourceLocation.parse(presetId);
            var preset = cn.blockforge.generated.createareofreight.bootstrap.RewardServices.presets()
                    .find(id).orElseThrow(() -> new IllegalArgumentException("数据组件预设不存在: " + id));
            return add(cargoType, preset.itemId().toString(), chanceWeight, quantityWeight,
                    false, 0, id.toString());
        }

        public RewardPoolBuilder addGuaranteed(String cargoType, String itemId, double quantityWeight) {
            return add(cargoType, itemId, 1.0D, quantityWeight, true, 0);
        }

        public RewardPoolBuilder addFixed(String cargoType, String itemId, int count) {
            return add(cargoType, itemId, 1.0D, 1.0D, true, count);
        }

        private RewardPoolSource build() {
            Map<String, List<RewardEntry>> snapshot = new LinkedHashMap<>();
            rewards.forEach((type, entries) -> snapshot.put(type, List.copyOf(entries)));
            Map<String, List<RewardEntry>> immutable = Map.copyOf(snapshot);
            Set<String> types = Set.copyOf(new LinkedHashSet<>(snapshot.keySet()));
            return new RewardPoolSource() {
                @Override public String id() { return id; }
                @Override public boolean isAvailable() { return true; }
                @Override public Set<String> cargoTypes() { return types; }
                @Override public List<RewardEntry> rewardsFor(String cargoType) {
                    return immutable.getOrDefault(normalizeCargoType(cargoType), List.of());
                }
            };
        }

        private static String normalizeCargoType(String cargoType) {
            return cargoType == null || cargoType.isBlank() ? "default" : cargoType.trim();
        }
    }
}
