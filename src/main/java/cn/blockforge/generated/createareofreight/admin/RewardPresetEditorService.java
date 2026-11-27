// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.admin;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;
import static cn.blockforge.generated.createareofreight.LocalizedMessages.failure;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackPreset;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs;
import cn.blockforge.generated.createareofreight.infrastructure.config.RewardPoolFileConfig;
import cn.blockforge.generated.createareofreight.infrastructure.config.RewardPresetFileConfig;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative, independently saved preset editor. No client file paths are accepted. */
public final class RewardPresetEditorService {
    private RewardPresetEditorService() {}
    public record Document(Path file, String contents) {}

    public static CompoundTag handle(ServerPlayer player, int containerId, CompoundTag request) throws Exception {
        if (!player.hasPermissions(2) || !(player.containerMenu instanceof AdminOrderEditorMenu menu)
                || menu.containerId != containerId) throw failure(text("message.create_aerofreight.validation.preset_editor_session", "订单编辑器会话已失效或没有管理员权限"));
        menu.checkPresetRequestRate(player.serverLevel().getGameTime());
        String action = request.getString("action");
        String selected = request.getString("id");
        if (!"load".equals(action)) {
            selected = mutate(RewardPresetFileConfig.directory(), player.registryAccess(), RewardPoolFileConfig.current(),
                    action, selected, request.getString("expected"), request.getString("name"),
                    request.getString("stack"), player.getMainHandItem());
            ModConfigs.markOrderDisplayChanged();
            RewardServices.clearConfigurationCaches();
            com.mojang.logging.LogUtils.getLogger().info("管理员 {} {} 数据组件预设 {}",
                    player.getGameProfile().getName(), action, selected);
        }
        CompoundTag result = snapshot(RewardPresetFileConfig.directory(), player.registryAccess());
        result.putString("selected", selected);
        result.putString("message", "load".equals(action) ? "" : text(
                "message.create_aerofreight.validation.preset_saved", "预设已保存并生效"));
        return result;
    }

    public static Map<ResourceLocation, Document> documents(Path directory, RegistryAccess access) throws Exception {
        RewardPresetFileConfig.prepare(directory, access); // Validate limits, duplicate IDs and API collisions first.
        Map<ResourceLocation, Document> result = new LinkedHashMap<>();
        try (var paths = Files.list(directory)) {
            for (Path path : paths.filter(p -> p.getFileName().toString().endsWith(".snbt")).sorted().toList()) {
                String text = Files.readString(path, StandardCharsets.UTF_8);
                result.put(RewardPresetFileConfig.parse(text, access).id(), new Document(path, text));
            }
        }
        return result;
    }

    public static CompoundTag snapshot(Path directory, RegistryAccess access) throws Exception {
        Map<ResourceLocation, Document> files = documents(directory, access);
        ListTag rows = new ListTag();
        for (var entry : files.entrySet()) {
            CompoundTag root = TagParser.parseTag(entry.getValue().contents());
            CompoundTag row = new CompoundTag();
            row.putString("id", entry.getKey().toString());
            row.putString("name", root.getString("name"));
            row.putString("item", root.getCompound("stack").getString("id"));
            row.putString("expected", fingerprint(entry.getValue().contents()));
            row.put("stack", root.getCompound("stack"));
            rows.add(row);
        }
        for (ResourceLocation id : RewardServices.presets().ids()) {
            if (files.containsKey(id)) continue;
            RewardStackPreset preset = RewardServices.filePresetRegistry().findApiPreset(id).orElse(null);
            if (preset == null) continue;
            CompoundTag row = new CompoundTag();
            row.putString("id", id.toString());
            row.putString("name", id.toString());
            row.putString("item", preset.itemId().toString());
            row.putBoolean("readonly", true);
            try {
                ItemStack stack = RewardServices.stacks().preview(preset.itemId().toString(), id.toString(), 1, 0L, access);
                if (!stack.isEmpty()) {
                    row.put("stack", stack.save(access));
                    row.putString("name", stack.getHoverName().getString());
                }
            } catch (RuntimeException ignored) { /* A third-party preview must not block management of other presets. */ }
            rows.add(row);
        }
        CompoundTag result = new CompoundTag();
        result.put("presets", rows);
        return result;
    }

    public static String mutate(Path directory, RegistryAccess access, RewardPoolFileConfig.Snapshot rewards,
                                String action, String selected, String expected, String name, String stackText,
                                ItemStack hand) throws Exception {
        Map<ResourceLocation, Document> files = documents(directory, access);
        ResourceLocation id;
        Path target;
        String replacement = null;
        if ("import".equals(action)) {
            if (hand.isEmpty()) throw failure(text("message.create_aerofreight.validation.import_empty", "请先将需要导入的物品拿在主手"));
            String suffix = UUID.randomUUID().toString().replace("-", "");
            id = ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "imported/" + suffix);
            target = directory.resolve("imported_" + suffix + ".snbt");
            replacement = RewardPresetFileConfig.serialize(id, hand.getHoverName().getString(), hand.copyWithCount(1), access);
        } else {
            if (!"save".equals(action) && !"delete".equals(action)) throw failure(text("message.create_aerofreight.validation.preset_action", "未知的预设操作"));
            id = ResourceLocation.parse(selected);
            Document document = files.get(id);
            if (document == null) throw failure(text("message.create_aerofreight.validation.preset_readonly", "预设不存在或由 API / KubeJS 注册，不能在此修改"));
            if (!fingerprint(document.contents()).equals(expected))
                throw failure(text("message.create_aerofreight.validation.preset_conflict", "预设已被其他管理员或外部文件修改，请刷新列表后重试"));
            target = document.file();
            if ("save".equals(action)) {
                if (name.isBlank() || name.length() > 64) throw failure(text("message.create_aerofreight.validation.preset_name_length", "预设名称须为 1~64 个字符"));
                if (stackText.getBytes(StandardCharsets.UTF_8).length > RewardPresetFileConfig.MAX_FILE_BYTES)
                    throw failure(text("message.create_aerofreight.validation.preset_stack_size", "物品数据不能超过 64 KiB"));
                CompoundTag root = new CompoundTag();
                root.putString("preset", id.toString());
                root.put("stack", TagParser.parseTag(stackText));
                var parsed = RewardPresetFileConfig.parse(root.toString(), access);
                ItemStack stack = parsed.apply(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(parsed.itemId())), new cn.blockforge.generated.createareofreight.api.reward.RewardStackContext(access, 0L, 0, id));
                replacement = RewardPresetFileConfig.serialize(id, name, stack, access);
            }
        }
        // Build and validate the complete candidate before touching either the live registry or any file.
        if (replacement == null) files.remove(id);
        else files.put(id, new Document(target, replacement));
        if (files.size() > RewardPresetFileConfig.MAX_PRESETS) throw failure(text("message.create_aerofreight.validation.preset_count", "预设不能超过 128 个"));
        Map<ResourceLocation, RewardStackPreset> candidate = new LinkedHashMap<>();
        long total = 0;
        for (var entry : files.entrySet()) {
            total += entry.getValue().contents().getBytes(StandardCharsets.UTF_8).length;
            candidate.put(entry.getKey(), RewardPresetFileConfig.parse(entry.getValue().contents(), access));
        }
        if (total > RewardPresetFileConfig.MAX_TOTAL_BYTES) throw failure(text("message.create_aerofreight.validation.preset_total_size", "预设合计不能超过 512 KiB"));
        RewardServices.filePresetRegistry().validateFilePresets(candidate);
        var prepared = new RewardPresetFileConfig.Prepared(candidate);
        RewardPresetFileConfig.validateReferences(rewards, prepared);
        if (Files.exists(target)) {
            Path backups = directory.resolve("backups");
            Files.createDirectories(backups);
            Files.copy(target, backups.resolve(target.getFileName() + "." + UUID.randomUUID() + ".bak"));
        }
        if (replacement == null) Files.delete(target);
        else atomicWrite(target, replacement);
        RewardPresetFileConfig.apply(prepared);
        return id.toString();
    }

    private static void atomicWrite(Path target, String text) throws Exception {
        Path temporary = Files.createTempFile(target.getParent(), "preset-", ".tmp");
        try {
            Files.writeString(temporary, text, StandardCharsets.UTF_8);
            try { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }

    public static String fingerprint(String text) throws Exception {
        return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
    }
}
