// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.config;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.failure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.stateFailure;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.detail;

import cn.blockforge.generated.createareofreight.api.reward.RewardStackPreset;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.StoredRewardStackPreset;
import cn.blockforge.generated.createareofreight.infrastructure.persistence.ResourceIdReader;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** File presets are prepared before publication and replaced atomically, separately from API presets. */
public final class RewardPresetFileConfig {
    public static final int MAX_FILE_BYTES = 65_536;
    public static final int MAX_TOTAL_BYTES = 524_288;
    public static final int MAX_PRESETS = 128;
    private static RegistryAccess registries;

    private RewardPresetFileConfig() {}

    public record Prepared(Map<ResourceLocation, RewardStackPreset> presets) {
        public Prepared { presets = Map.copyOf(presets); }
    }

    public static Path directory() {
        return FMLPaths.CONFIGDIR.get().resolve(ModConfigs.CONFIG_DIRECTORY).resolve("rewards/presets");
    }

    public static void start(MinecraftServer server) {
        registries = server.registryAccess();
        try {
            Prepared prepared = prepareReload();
            validateReferences(RewardPoolFileConfig.current(), prepared);
            apply(prepared);
            ModConfigs.markOrderDisplayChanged();
        } catch (Exception exception) {
            com.mojang.logging.LogUtils.getLogger().error("加载奖励物品预设失败：{}", detail(exception), exception);
        }
    }

    public static void stop() {
        registries = null;
        RewardServices.filePresetRegistry().replaceFilePresets(Map.of());
    }

    public static Prepared prepareReload() throws Exception {
        return prepare(directory(), registries);
    }

    public static Prepared prepare(Path directory, RegistryAccess access) throws Exception {
        Files.createDirectories(directory);
        Map<ResourceLocation, RewardStackPreset> presets = new LinkedHashMap<>();
        long total = 0;
        try (var stream = Files.list(directory)) {
            var files = stream.filter(path -> path.getFileName().toString().endsWith(".snbt")).sorted().toList();
            if (files.size() > MAX_PRESETS) throw failure(text("message.create_aerofreight.validation.preset_file_count", "奖励物品预设文件不能超过 %s 个", MAX_PRESETS));
            for (Path file : files) {
                try {
                    long size = Files.size(file);
                    total += size;
                    if (size > MAX_FILE_BYTES || total > MAX_TOTAL_BYTES)
                        throw failure(text("message.create_aerofreight.validation.preset_file_size", "预设文件超过大小限制（单个 64 KiB，合计 512 KiB）"));
                    if (access == null) throw stateFailure(text("message.create_aerofreight.validation.registry_unready", "服务器物品注册表尚未就绪"));
                    var preset = parse(Files.readString(file, StandardCharsets.UTF_8), access);
                    if (presets.putIfAbsent(preset.id(), preset) != null)
                        throw failure(text("message.create_aerofreight.validation.preset_duplicate", "重复的预设 ID：%s", preset.id()));
                } catch (Exception exception) {
                    throw new IllegalArgumentException(file.toAbsolutePath() + "：" + detail(exception), exception);
                }
            }
        }
        RewardServices.filePresetRegistry().validateFilePresets(presets);
        return new Prepared(presets);
    }

    public static void apply(Prepared prepared) {
        RewardServices.filePresetRegistry().replaceFilePresets(prepared.presets());
    }

    public static void validateReferences(RewardPoolFileConfig.Snapshot rewards, Prepared prepared) {
        validateEntries("general", rewards.general(), prepared);
        rewards.pools().forEach((id, entries) -> validateEntries(id, entries, prepared));
    }

    private static void validateEntries(String pool, java.util.List<cn.blockforge.generated.createareofreight.api.reward.RewardEntry> entries,
                                       Prepared prepared) {
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            if (!entry.hasPreset()) continue;
            ResourceLocation id = ResourceLocation.parse(entry.presetId());
            RewardStackPreset preset = prepared.presets().get(id);
            if (preset == null) preset = RewardServices.filePresetRegistry().findApiPreset(id).orElse(null);
            if (preset == null || !preset.itemId().toString().equals(entry.itemId()))
                throw failure(text("message.create_aerofreight.validation.preset_reference", "奖励池 %s 第 %s 项 preset=%s 不存在或与物品 %s 不匹配", pool, (i + 1), id, entry.itemId()));
        }
    }

    public static StoredRewardStackPreset parse(String text, RegistryAccess access) throws Exception {
        CompoundTag root = TagParser.parseTag(text);
        String savedId = root.getString("preset");
        ResourceLocation id = ResourceIdReader.parse(savedId);
        if (id == null) {
            throw failure(text("message.create_aerofreight.validation.preset_id_invalid",
                    "预设文件中的 preset 必须是有效且非空的资源 ID"));
        }
        ItemStack stack = ItemStack.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, access), root.get("stack"))
                .getOrThrow(message -> failure(text("message.create_aerofreight.validation.preset_stack_invalid", "stack 数据组件无效：%s", message)));
        return new StoredRewardStackPreset(id, stack);
    }

    public static String serialize(ResourceLocation id, String name, ItemStack stack, RegistryAccess access) {
        CompoundTag root = new CompoundTag();
        root.putString("preset", id.toString());
        root.putString("name", name);
        root.put("stack", stack.copyWithCount(1).save(access));
        String text = root + "\n";
        if (text.getBytes(StandardCharsets.UTF_8).length > MAX_FILE_BYTES)
            throw failure(text("message.create_aerofreight.validation.preset_import_size", "主手物品的数据过大，预设最多允许 64 KiB"));
        try {
            StoredRewardStackPreset restored = parse(text, access);
            ItemStack roundTrip = restored.apply(stack, new cn.blockforge.generated.createareofreight.api.reward.RewardStackContext(
                    access, 0L, 0, id));
            if (!ItemStack.isSameItemSameComponents(stack, roundTrip))
                throw failure(text("message.create_aerofreight.validation.preset_roundtrip", "物品包含无法完整保存的数据组件，不能作为持久化奖励导入"));
        } catch (Exception exception) {
            throw failure(text("message.create_aerofreight.validation.preset_restore", "物品数据无法保存和恢复：%s", detail(exception)), exception);
        }
        return text;
    }
}
