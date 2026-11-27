// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.FreightCompassBindingSavedData;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements;
import dev.simulated_team.simulated.index.SimDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

/** 不借用原版磁石组件的独立货运目标指南针。 */
public final class FreightCompassItem extends Item {
    private static final Map<Player, ReconcileStamp> RECONCILE_STAMPS =
            Collections.synchronizedMap(new WeakHashMap<>());

    public FreightCompassItem(Properties properties) {
        super(properties);
    }

    public static boolean isFreightCompass(ItemStack stack) {
        return !stack.isEmpty() && stack.is(GeneratedMod.FREIGHT_COMPASS.get());
    }

    public static FreightCompassTarget target(ItemStack stack) {
        return isFreightCompass(stack) ? stack.get(GeneratedMod.FREIGHT_COMPASS_TARGET.get()) : null;
    }

    public static void bind(ServerLevel level, Player player, ItemStack stack, ActiveFreightOrder order,
                            BlockPos destination) {
        if (!isFreightCompass(stack)) return;
        FreightCompassTarget current = target(stack);
        UUID bindingId = FreightCompassBindingSavedData.get(level.getServer())
                .activate(current, player.getUUID(), order.id());
        stack.set(GeneratedMod.FREIGHT_COMPASS_TARGET.get(), new FreightCompassTarget(bindingId, player.getUUID(),
                order.id(), GlobalPos.of(level.dimension(), destination.immutable())));
        // 导航台只检查它自己的目标组件；具体坐标仍由上面的货运组件提供。
        stack.set(SimDataComponents.TARGET, GeneratedMod.FREIGHT_COMPASS_NAVIGATION_TARGET.get());
        removeForeignCompassTargets(stack);
        if (player instanceof ServerPlayer serverPlayer) {
            FreightAdvancements.trigger(serverPlayer, FreightAdvancements.Action.BIND_COMPASS);
        }
    }

    public static boolean clear(ServerLevel level, ItemStack stack) {
        FreightCompassTarget target = target(stack);
        if (target == null) return false;
        FreightCompassBindingSavedData.get(level.getServer()).deactivate(target.bindingId());
        clearComponents(stack);
        return true;
    }

    public static void invalidateOrder(ServerLevel level, Player player, String orderId) {
        FreightCompassBindingSavedData data = FreightCompassBindingSavedData.get(level.getServer());
        data.invalidateOrder(player.getUUID(), orderId);
        clearInvalidInventoryCompasses(player, data);
    }

    public static void reconcile(ServerLevel level, Player player, Collection<ActiveFreightOrder> orders) {
        Set<String> activeIds = orders.stream().map(ActiveFreightOrder::id).collect(Collectors.toSet());
        long tick = level.getGameTime();
        synchronized (RECONCILE_STAMPS) {
            ReconcileStamp previous = RECONCILE_STAMPS.get(player);
            if (previous != null && previous.tick() == tick && previous.orderIds().equals(activeIds)) return;
            RECONCILE_STAMPS.put(player, new ReconcileStamp(tick, Set.copyOf(activeIds)));
        }
        FreightCompassBindingSavedData data = FreightCompassBindingSavedData.get(level.getServer());
        data.reconcile(player.getUUID(), activeIds);
        clearInvalidInventoryCompasses(player, data);
    }

    /** 菜单自己的临时槽不属于玩家 Inventory，删除成功后由菜单显式调用。 */
    public static void clearIfOrder(ItemStack stack, UUID owner, String orderId) {
        FreightCompassTarget target = target(stack);
        if (target != null && target.owner().equals(owner) && target.orderId().equals(orderId)) {
            clearComponents(stack);
        }
    }

    private static void clearInvalidInventoryCompasses(Player player, FreightCompassBindingSavedData data) {
        Inventory inventory = player.getInventory();
        boolean changed = false;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            FreightCompassTarget target = target(stack);
            if (target != null && !data.isActive(target)) {
                clearComponents(stack);
                changed = true;
            }
        }
        if (changed) inventory.setChanged();
    }

    private static void clearComponents(ItemStack stack) {
        stack.remove(GeneratedMod.FREIGHT_COMPASS_TARGET.get());
        stack.remove(SimDataComponents.TARGET);
        removeForeignCompassTargets(stack);
    }

    private static void removeForeignCompassTargets(ItemStack stack) {
        stack.remove(DataComponents.LODESTONE_TRACKER);
        stack.remove(SimDataComponents.LODESTONE_COMPASS_SUBLEVEL_TRACKER);
        stack.remove(SimDataComponents.COMPASS_PLACER_UUID);
    }

    private record ReconcileStamp(long tick, Set<String> orderIds) {}

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || target(stack) == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (level instanceof ServerLevel serverLevel && clear(serverLevel, stack)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.freight_compass_reset"), false);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        if (!(entity instanceof ServerPlayer player) || entity.tickCount % 20 != slotId % 20) return;
        FreightCompassTarget target = target(stack);
        if (target != null && !FreightCompassBindingSavedData.get(player.getServer()).isActive(target)) {
            clearComponents(stack);
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return target(stack) != null || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip,
                                TooltipFlag flag) {
        FreightCompassTarget target = target(stack);
        if (target == null) {
            tooltip.add(Component.translatable("tooltip.create_aerofreight.freight_compass.unbound")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.translatable("tooltip.create_aerofreight.freight_compass.order", target.orderId())
                .withStyle(ChatFormatting.AQUA));
        BlockPos pos = target.destination().pos();
        tooltip.add(Component.translatable("tooltip.create_aerofreight.freight_compass.destination",
                pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GRAY));
    }
}
