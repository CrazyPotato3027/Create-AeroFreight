// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.reward;

import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.api.reward.RewardPoolSource;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** 按注册顺序合并可用来源，并缓存不可变的最终奖励池。 */
public final class DefaultRewardPoolRegistry implements RewardPoolRegistry {
    private static final String DEFAULT_POOL = "default";
    private final List<RewardPoolSource> sources = new CopyOnWriteArrayList<>();
    private final ConcurrentMap<String, List<RewardEntry>> cache = new ConcurrentHashMap<>();

    @Override
    public synchronized void register(RewardPoolSource source) {
        Objects.requireNonNull(source, "source");
        String sourceId = Objects.requireNonNull(source.id(), "source.id");
        ResourceLocation.parse(sourceId);
        if (sources.stream().anyMatch(existing -> existing.id().equals(sourceId))) {
            throw new IllegalArgumentException("重复的奖励池来源: " + sourceId);
        }
        sources.add(source);
        cache.clear();
    }

    @Override
    public Set<String> cargoTypes() {
        LinkedHashSet<String> types = new LinkedHashSet<>();
        for (RewardPoolSource source : sources) {
            types.addAll(source.cargoTypes());
        }
        types.remove(DEFAULT_POOL);
        return Collections.unmodifiableSet(types);
    }

    @Override
    public List<RewardEntry> poolFor(String cargoType) {
        String type = cargoType == null || cargoType.isBlank() ? DEFAULT_POOL : cargoType;
        return cache.computeIfAbsent(type, this::merge);
    }

    /** 配置热加载后丢弃已经合并的奖励池；注册的兼容来源保持不变。 */
    public void clearCache() {
        cache.clear();
    }

    private List<RewardEntry> merge(String cargoType) {
        List<RewardEntry> merged = new ArrayList<>();
        for (RewardPoolSource source : sources) {
            if (source.isAvailable()) merged.addAll(source.rewardsFor(cargoType));
        }
        if (merged.isEmpty() && !DEFAULT_POOL.equals(cargoType)) return merge(DEFAULT_POOL);
        return List.copyOf(merged);
    }
}
