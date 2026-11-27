// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.FreightRewards;
import cn.blockforge.generated.createareofreight.OrderRewardOptions;
import cn.blockforge.generated.createareofreight.OrderRewardSnapshot;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.api.event.FreightOrderSnapshot;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.application.order.OrderTemplateParser;
import cn.blockforge.generated.createareofreight.client.ui.RewardPreviewLayout;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightLifecycleEvents;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Actual item/NBT/network round trips beyond 64 entries, byte budgets and narrow-card layout. */
public final class RewardDetailsRegression {
    public static void main(String[] args) throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        // Standalone bootstrap has no NeoForge registry event; mark the two wire registries as synced.
        var sync = Class.forName("net.neoforged.neoforge.registries.BaseMappedRegistry")
                .getDeclaredMethod("setSync", boolean.class);
        sync.setAccessible(true);
        sync.invoke(BuiltInRegistries.ITEM, true);
        sync.invoke(BuiltInRegistries.DATA_COMPONENT_TYPE, true);
        RegistryAccess registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        disabledRewardOptionsSurviveOrderPersistence();
        List<ItemStack> rewards = new ArrayList<>();
        for (int i = 0; i < 137; i++) {
            ItemStack stack = new ItemStack(Items.EMERALD, i + 1);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Reward " + i));
            CompoundTag data = new CompoundTag(); data.putInt("index", i);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data)); rewards.add(stack);
        }
        rewards.get(0).setCount(1_000);
        require(OrderRewardSnapshot.copy(rewards).size() == 137, "complete snapshots must not stop at 64 entries");
        CompoundTag summaryTag = new CompoundTag(); OrderRewardSnapshot.save(summaryTag, rewards, registries);
        require(summaryTag.getInt(OrderRewardSnapshot.TOTAL_KEY) == 137
                        && OrderRewardSnapshot.load(summaryTag, registries).size() == OrderRewardSnapshot.INLINE_STACKS,
                "card NBT must retain the full total while syncing only a compact head");
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries,
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        try {
            OrderRewardSnapshot.write(buffer, rewards);
            var summary = OrderRewardSnapshot.readSummary(buffer);
            require(summary.total() == 137 && summary.stacks().size() == OrderRewardSnapshot.INLINE_STACKS
                            && ItemStack.isSameItemSameComponents(summary.stacks().get(0), rewards.get(0))
                            && summary.stacks().get(0).getCount() == 1_000
                            && buffer.readableBytes() == 0,
                    "binary summary must round-trip its total, components and bounded entry count");
        } finally { buffer.release(); }
        int offset = 0, pages = 0;
        while (offset < rewards.size()) {
            CompoundTag page = OrderRewardSnapshot.page(rewards, offset, registries);
            var entries = page.getList("Entries", Tag.TAG_COMPOUND);
            require(page.getString("Error").isEmpty() && page.getInt("Total") == 137 && page.getInt("Offset") == offset
                            && !entries.isEmpty() && entries.size() <= OrderRewardSnapshot.PAGE_STACKS,
                    "every page must expose its exact total and absolute offset");
            for (int i = 0; i < entries.size(); i++) {
                ItemStack stack = OrderRewardSnapshot.decodeStack(entries.getCompound(i), registries);
                require(stack.getCount() == rewards.get(offset + i).getCount()
                                && ItemStack.isSameItemSameComponents(stack, rewards.get(offset + i)),
                        "pagination must preserve quantities/components without omissions or duplicate rows");
            }
            offset += entries.size(); pages++;
        }
        require(offset == 137 && pages > 1, "all entries beyond the old cap must be reachable");
        ItemStack highCount = rewards.get(0).copyWithCount(1_000);
        var highPage = OrderRewardSnapshot.page(List.of(highCount), 0, registries);
        ItemStack highDecoded = OrderRewardSnapshot.decodeStack(highPage.getList("Entries", Tag.TAG_COMPOUND).getCompound(0), registries);
        require(highDecoded.getCount() == 1_000 && ItemStack.isSameItemSameComponents(highDecoded, highCount),
                "large reward quantities must not be truncated by vanilla's 99-item NBT count limit");
        require(!OrderRewardSnapshot.page(rewards, -1, registries).getString("Error").isEmpty()
                        && !OrderRewardSnapshot.page(rewards, 138, registries).getString("Error").isEmpty(),
                "forged page offsets must be rejected");
        ItemStack large = rewards.get(0).copy();
        CompoundTag content = new CompoundTag(); content.putString("payload", "x".repeat(12_000));
        large.set(DataComponents.CUSTOM_DATA, CustomData.of(content));
        var limited = OrderRewardSnapshot.page(java.util.Collections.nCopies(20, large), 0, registries);
        int limitedSize = limited.getList("Entries", Tag.TAG_COMPOUND).size();
        require(limitedSize > 0 && limitedSize < 20 && OrderRewardSnapshot.encodedSize(limited) < OrderRewardSnapshot.PAGE_BYTES + 256,
                "component-heavy pages must also be bounded by bytes, not only entry count");
        content.putString("payload", "x".repeat(52_000)); large.set(DataComponents.CUSTOM_DATA, CustomData.of(content));
        require(OrderRewardSnapshot.page(List.of(large), 0, registries).getString("Error").isEmpty(),
                "valid component presets below the existing 64 KiB import limit must remain viewable");
        content.putString("payload2", "x".repeat(60_000));
        content.putString("payload3", "x".repeat(60_000));
        large.set(DataComponents.CUSTOM_DATA, CustomData.of(content));
        require(OrderRewardSnapshot.page(List.of(large), 0, registries).getString("Error").equals("oversized"),
                "oversized items must produce an explicit error instead of disappearing silently");
        CompoundTag largeHead = new CompoundTag(); OrderRewardSnapshot.save(largeHead, List.of(large), registries);
        require(largeHead.getInt(OrderRewardSnapshot.TOTAL_KEY) == 1 && OrderRewardSnapshot.load(largeHead, registries).isEmpty(),
                "an omitted heavy inline item must still have a visible detail count");
        for (int width : new int[]{60, 100, 146, 166, 174}) for (int total : new int[]{0, 1, 4, 8, 64, 137, 100_000}) {
            var layout = RewardPreviewLayout.inline(width, 84, 55, Math.min(total, 8), total);
            require(layout.icons() >= 0 && layout.icons() <= Math.min(8, total)
                            && layout.labelWidth() + layout.buttonWidth() <= width
                            && (layout.icons() == total || layout.buttonWidth() > 0),
                    "narrow cards must reserve an overflow button without hiding the remaining count");
        }
        require(RewardPreviewLayout.scroll(Integer.MAX_VALUE - 2, 20, Integer.MAX_VALUE, 9) == Integer.MAX_VALUE - 9
                        && RewardPreviewLayout.scroll(0, -20, 2, 9) == 0,
                "scroll clamps must handle short lists and large totals safely");
        checkIntegration(args.length == 0 ? Path.of(".") : Path.of(args[0]));
        System.out.println("Reward details regression passed: 137 rewards, full totals, components, byte limits and overflow layout.");
    }

    private static void checkIntegration(Path root) throws Exception {
        Path pkg = root.resolve("src/main/java/cn/blockforge/generated/createareofreight");
        String service = Files.readString(pkg.resolve("application/reward/RewardDetailsService.java"));
        require(service.contains("request.containerId() != menu.containerId") && service.contains("!menu.stillValid(player)")
                        && service.contains("100_000_000L") && service.contains("WeakHashMap")
                        && service.contains("session.revision != revision") && service.contains("o.createdAt() == time")
                        && service.contains("o.acceptedAt() == time") && service.contains("snapshotId() == session.token"),
                "server details must validate menu/identity, rate-limit requests and invalidate cached reload snapshots");
        for (String screen : List.of("DispatchStationScreen", "PlayerDispatchStationScreen", "FreightManifestScreen")) {
            String source = Files.readString(pkg.resolve("client/" + screen + ".java"));
            require(source.contains("drawOrderRewards(") && source.contains("order.rewardPreviewTotal()")
                            && source.contains("if (hasRewardDetails()) return super.mouseScrolled"),
                    "all order screens must expose complete reward details and isolate popup scrolling");
        }
        String overlay = Files.readString(pkg.resolve("client/RewardDetailsOverlay.java"));
        require(overlay.contains("payload.requestId() != pendingRequest") && overlay.contains("rows.clear(); scroll = 0;")
                        && overlay.contains("rows.size() > 192") && overlay.contains("graphics.renderTooltip(font, hovered"),
                "late responses, snapshot resets, bounded client rows and original tooltips must be handled");
        for (String menu : List.of("block/DispatchStationMenu", "block/PlayerDispatchStationMenu", "item/FreightManifestMenu")) {
            require(Files.readString(pkg.resolve(menu + ".java")).contains("RewardDetailsService.close(this, player)"),
                    "closing any order menu must immediately release its server reward cache");
        }
        require(service.contains("if (player instanceof ServerPlayer) SESSIONS.remove(menu)"),
                "integrated-server client menu closure must not access the server's weak cache from another thread");
    }
    private static void disabledRewardOptionsSurviveOrderPersistence() {
        var legacy = OrderTemplateParser.parse("legacy|size=1x1x1|chance=1.0");
        var skipped = OrderTemplateParser.parse("skipped|size=1x1x1|chance=1.0|rewardPool=random"
                + "|generalRewards=false|specialRewards=false|experienceReward=false");
        require(legacy != null && legacy.rewardOptions().equals(OrderRewardOptions.ALL),
                "older template rows must still grant all rewards");
        var noRewards = new OrderRewardOptions(false, false, false);
        require(skipped != null && skipped.rewardOptions().equals(noRewards)
                        && skipped.resolveRewardPool("mining", null).equals("random"),
                "disabled random pool must be kept as configuration without drawing from it");

        CompoundTag saved = new CompoundTag();
        saved.putString("Id", "test");
        var old = StationWorldData.FreightOrder.loadFromData(saved);
        require(old.rewardOptions().equals(OrderRewardOptions.ALL),
                "orders saved before reward choices must retain all rewards");
        saved.putInt("SkippedRewards", 7);
        var pending = StationWorldData.FreightOrder.loadFromData(saved).withAssignedPlatformNumber(1);
        require(StationWorldData.FreightOrder.loadFromData(pending.saveForData()).rewardOptions().equals(noRewards),
                "pending orders must preserve disabled choices when copied and saved");
        var accepted = ActiveFreightOrder.accept(pending, BlockPos.ZERO, BlockPos.ZERO, "", 42L);
        CompoundTag acceptedSave = accepted.save(null);
        acceptedSave.putString("OrderDimension", "minecraft:overworld");
        var snapshot = FreightLifecycleEvents.snapshot(ActiveFreightOrder.load(acceptedSave, null));
        require(!snapshot.generalRewardsEnabled() && !snapshot.specialRewardsEnabled()
                        && !snapshot.experienceRewardEnabled(),
                "active order persistence must carry disabled choices into the lifecycle snapshot");
        var oldSnapshot = new FreightOrderSnapshot("old", "legacy", OrderTemplateSource.NORMAL, "test", "test",
                "normal", false, 50, 1, 1, 1, 1, 10, 0L, 100, 0L, 0L, 0L,
                BlockPos.ZERO, BlockPos.ZERO, "", BlockPos.ZERO, null, "", 1.0D);
        require(oldSnapshot.generalRewardsEnabled() && oldSnapshot.specialRewardsEnabled()
                        && oldSnapshot.experienceRewardEnabled(),
                "calling the previous snapshot constructor must keep all rewards enabled");

        var inline = List.of(new RewardEntry("minecraft:diamond", 1.0D, 1.0D));
        require(FreightRewards.calculate("ignored", 1, -1, -1, -1, 100, 1L, 1.0D, false, inline,
                        noRewards).isEmpty()
                        && OrderRewardSnapshot.calculate("ignored", 1, 1, 1, 1, 100, 1L, "unused",
                        noRewards, null).isEmpty(),
                "disabling item rewards must skip both calculation and preview, including inline items");
        var specialOnly = FreightRewards.calculate("ignored", 1, -1, -1, -1, 100, 1L, 1.0D, false, inline,
                new OrderRewardOptions(false, true, true));
        require(specialOnly.size() == 1 && specialOnly.getFirst().itemId().equals("minecraft:diamond"),
                "disabling general rewards must leave enabled special rewards intact");
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
