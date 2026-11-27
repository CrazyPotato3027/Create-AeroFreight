// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.*;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierCategory;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs;
import cn.blockforge.generated.createareofreight.modifier.ModifierCatalog;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** 主线程按配置修订缓存快照；登录时发送，成功热加载后广播，服务器停止时释放。 */
public final class DisplayConfigSyncService {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static MinecraftServer cachedServer;
    private static long revision = Long.MIN_VALUE;
    private static CompoundTag cached;
    private DisplayConfigSyncService() {}

    public static void send(ServerPlayer player) {
        if (refresh(player.getServer())) broadcast(player.getServer());
        else PacketDistributor.sendToPlayer(player, new DisplayConfigSyncPayload(cached.copy()));
    }

    public static void tick(MinecraftServer server) {
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        if (refresh(server)) broadcast(server);
    }

    private static void broadcast(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers())
            PacketDistributor.sendToPlayer(player, new DisplayConfigSyncPayload(cached.copy()));
    }

    public static void clear() {
        cachedServer = null;
        cached = null;
        revision = Long.MIN_VALUE;
    }

    private static boolean refresh(MinecraftServer server) {
        long next = ModConfigs.orderDisplayRevision();
        if (cachedServer == server && cached != null && revision == next) return false;
        CompoundTag result = build(server);
        cachedServer = server;
        revision = next;
        cached = result;
        return true;
    }

    private static CompoundTag build(MinecraftServer server) {
        CompoundTag root = new CompoundTag();
        ListTag templates = new ListTag();
        for (var template : SpecialFreightOrdersConfig.templates()) {
            CompoundTag tag = new CompoundTag();
            tag.putString("id", template.id());
            tag.putString("cargo", template.cargoType());
            tag.putInt("width", template.width());
            tag.putInt("height", template.height());
            tag.putInt("length", template.length());
            tag.putBoolean("random", template.randomSize());
            if (template.fixedDestination() != null)
                tag.putLong("destination", template.fixedDestination().asLong());
            templates.add(tag);
        }
        root.put("templates", templates);
        ListTag modifiers = new ListTag();
        for (var definition : ModifierCatalog.definitions()) {
            CompoundTag tag = new CompoundTag();
            tag.putString("id", definition.id());
            tag.putString("category", definition.category().name());
            tag.putString("name", definition.nameKey());
            tag.putString("effect", definition.effectKey());
            tag.putString("value", definition.value());
            tag.putInt("score", definition.score());
            if (definition.exclusiveGroup() != null) tag.putString("exclusiveGroup", definition.exclusiveGroup().toString());
            modifiers.add(tag);
        }
        root.put("modifiers", modifiers);
        CompoundTag defaults = new CompoundTag();
        for (ModifierCategory category : ModifierCategory.values()) {
            String id = ModifierCatalog.defaultId(category);
            if (id != null) defaults.putString(category.name(), id);
        }
        root.put("defaults", defaults);
        CompoundTag packing = new CompoundTag();
        PackingMachineConfig.inputValues().forEach((id, score) -> packing.putInt(id.toString(), score));
        root.put("packing", packing);
        root.putInt("packingTarget", PackingMachineConfig.TARGET_SCORE.get());
        ListTag rewards = new ListTag();
        Set<String> seen = new HashSet<>();
        for (var reward : FreightRewardsConfig.generalRewards())
            addReward(server, rewards, seen, reward.itemId(), reward.presetId());
        for (String pool : FreightRewardsConfig.poolIds())
            for (var reward : FreightRewardsConfig.poolFor(pool))
                addReward(server, rewards, seen, reward.itemId(), reward.presetId());
        for (var id : RewardServices.presets().ids()) {
            RewardServices.presets().find(id).ifPresent(preset ->
                    addReward(server, rewards, seen, preset.itemId().toString(), id.toString()));
        }
        root.put("rewards", rewards);
        return root;
    }

    private static void addReward(MinecraftServer server, ListTag rewards, Set<String> seen,
                                  String item, String preset) {
        if (!seen.add(item + "|" + preset)) return;
        try {
            var stack = RewardServices.stacks().preview(item, preset, 1, 0L, server.registryAccess());
            if (stack.isEmpty()) return;
            CompoundTag tag = new CompoundTag();
            tag.putString("item", item);
            tag.putString("preset", preset);
            tag.put("stack", stack.save(server.registryAccess()));
            rewards.add(tag);
        } catch (RuntimeException exception) {
            // 第三方预设/修饰器失败不能让登录或服务器 tick 中断；其它快照照常发送。
            LOGGER.warn("无法生成奖励展示快照：物品={}，预设={}", item, preset, exception);
        }
    }
}
