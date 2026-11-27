// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.reward;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.failure;

import cn.blockforge.generated.createareofreight.api.reward.RewardStackPreset;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** 按注册顺序保存预设，并拒绝重复稳定 ID。 */
public final class DefaultRewardStackPresetRegistry implements RewardStackPresetRegistry {
    private final Map<ResourceLocation, RewardStackPreset> presets = new LinkedHashMap<>();
    private Map<ResourceLocation, RewardStackPreset> filePresets = Map.of();

    @Override
    public synchronized void register(RewardStackPreset preset) {
        Objects.requireNonNull(preset, "preset");
        ResourceLocation id = cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(Objects.requireNonNull(preset.id(), "preset.id"));
        Objects.requireNonNull(preset.itemId(), "preset.itemId");
        if (filePresets.containsKey(id) || presets.putIfAbsent(id, preset) != null) {
            throw failure(text("message.create_aerofreight.validation.preset_registration_duplicate", "重复的数据组件预设: %s", id));
        }
    }

    @Override
    public synchronized Optional<RewardStackPreset> find(ResourceLocation id) {
        RewardStackPreset result = presets.containsKey(id) ? presets.get(id) : filePresets.get(id);
        if (result == null) {
            ResourceLocation current = cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(id);
            ResourceLocation legacy = current != null && current.getNamespace().equals("create_aerofreight")
                    ? ResourceLocation.fromNamespaceAndPath("create_areofreight", current.getPath()) : current;
            result = presets.get(current);
            if (result == null) result = filePresets.get(current);
            if (result == null) result = presets.get(legacy);
            if (result == null) result = filePresets.get(legacy);
        }
        return Optional.ofNullable(result);
    }

    @Override
    public synchronized List<ResourceLocation> ids() {
        var ids = new java.util.LinkedHashSet<>(presets.keySet());
        ids.addAll(filePresets.keySet());
        return List.copyOf(ids);
    }

    public synchronized void validateFilePresets(Map<ResourceLocation, RewardStackPreset> next) {
        for (var entry : next.entrySet()) {
            if (presets.containsKey(entry.getKey()))
                throw failure(text("message.create_aerofreight.validation.file_preset_api", "文件预设与 API 预设 ID 重复：%s", entry.getKey()));
            if (!entry.getKey().equals(entry.getValue().id()))
                throw failure(text("message.create_aerofreight.validation.file_preset_id", "文件预设 ID 不一致：%s", entry.getKey()));
        }
    }

    public synchronized Optional<RewardStackPreset> findApiPreset(ResourceLocation id) {
        return Optional.ofNullable(presets.get(cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonical(id)));
    }

    public synchronized void replaceFilePresets(Map<ResourceLocation, RewardStackPreset> next) {
        validateFilePresets(next);
        filePresets = Map.copyOf(next);
    }
}
