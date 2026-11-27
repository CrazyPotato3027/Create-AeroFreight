// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock;
import cn.blockforge.generated.createareofreight.api.modifier.ModifierDefinition;
import cn.blockforge.generated.createareofreight.modifier.ModifierCatalog;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;

/** 由玩家组合词条并在玩家配送站生成一次词条订单的创造模式票券。 */
public final class ModifierOrderTicketItem extends Item {
    public ModifierOrderTicketItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static ModifierOrderSnapshot snapshot(ItemStack stack) {
        if (!stack.is(GeneratedMod.MODIFIER_ORDER_TICKET.get())) return ModifierOrderSnapshot.empty();
        return ModifierOrderSnapshot.decode(stack.getOrDefault(
                GeneratedMod.MODIFIER_ORDER_DATA.get(), ModifierOrderSnapshot.empty().encode()));
    }

    public static void setSnapshot(ItemStack stack, ModifierOrderSnapshot snapshot) {
        if (stack.is(GeneratedMod.MODIFIER_ORDER_TICKET.get())) {
            stack.set(GeneratedMod.MODIFIER_ORDER_DATA.get(), snapshot.encode());
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (snapshot(stack).confirmed()) return InteractionResultHolder.pass(stack);
        if (level instanceof ServerLevel && player instanceof ServerPlayer serverPlayer) {
            ModifierOrderTicketMenu.open(serverPlayer, hand);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        ModifierOrderSnapshot snapshot = snapshot(stack);
        if (player == null || !snapshot.confirmed()) return InteractionResult.PASS;
        if (!context.getLevel().getBlockState(context.getClickedPos())
                .is(GeneratedMod.PLAYER_DISPATCH_STATION.get())) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos stationPos = context.getClickedPos();
        if (PlayerDispatchStationBlock.isOnPhysicalStructure(level, stationPos)) {
            PlayerDispatchStationBlock.denyPhysicalStructure(player);
            return InteractionResult.CONSUME;
        }
        boolean refreshed = PlayerStationData.get(level).refreshWithModifierTicket(level, stationPos, snapshot);
        if (refreshed) {
            stack.shrink(1);
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.modifier_ticket_refreshed"), false);
        } else {
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.modifier_ticket_refresh_failed")
                    .withStyle(ChatFormatting.RED), false);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return snapshot(stack).confirmed() || super.isFoil(stack);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        String encoded = stack.getOrDefault(GeneratedMod.MODIFIER_ORDER_DATA.get(), "v1|0|");
        String[] fields = encoded.split("\\|", -1);
        boolean confirmed = fields.length == 3 && "v1".equals(fields[0]) && "1".equals(fields[1]);
        if (!confirmed) {
            tooltip.add(Component.translatable("tooltip.create_aerofreight.modifier_ticket.unbound")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.create_aerofreight.modifier_ticket.hold_shift",
                            Component.literal("Shift").withStyle(ChatFormatting.YELLOW))
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        var display = cn.blockforge.generated.createareofreight.client.ServerDisplayState.current();
        if (display == null) return;
        List<String> ids = fields[2].isBlank() ? List.of() : List.of(fields[2].split(","));
        ModifierOrderSnapshot.Attributes attributes = ModifierOrderSnapshot.resolveAttributes(
                ids, display.modifiers(), display.defaults());
        tooltip.add(Component.translatable("tooltip.create_aerofreight.modifier_ticket.size",
                attributes.width(), attributes.height(), attributes.length()).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("screen.create_aerofreight.modifier_ticket.friction",
                value("friction", attributes.friction())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("screen.create_aerofreight.modifier_ticket.mass",
                value("mass", attributes.mass())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("screen.create_aerofreight.modifier_ticket.elasticity",
                value("elasticity", attributes.elasticity())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("screen.create_aerofreight.modifier_ticket.strength",
                value("strength", attributes.strength())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("screen.create_aerofreight.modifier_ticket.order_type",
                value("order", attributes.orderType())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("screen.create_aerofreight.modifier_ticket.deadline",
                attributes.express()
                        ? String.format(java.util.Locale.ROOT, "×%.1f", attributes.deadlineMultiplier())
                        : Component.translatable("screen.create_aerofreight.modifier_ticket.deadline.none"))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("screen.create_aerofreight.modifier_ticket.reward_pool",
                value("reward", attributes.rewardPool())).withStyle(ChatFormatting.GRAY));
        for (ModifierDefinition definition : ModifierCatalog.selectedDefinitions(ids, display.modifiers())) {
            tooltip.add(ModifierDefinition.display(definition.nameKey())
                    .append(Component.literal("  " + signed(definition.score())))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.create_aerofreight.modifier_ticket.score",
                attributes.score(), attributes.rewardScalePercent()).withStyle(ChatFormatting.GOLD));
    }

    private static String signed(int value) {
        return value > 0 ? "+" + value : Integer.toString(value);
    }

    private static Component value(String category, String value) {
        if ("reward".equals(category)) return cn.blockforge.generated.createareofreight.BuiltinFreightNames.poolComponent(value);
        return Component.translatable("screen.create_aerofreight.modifier_ticket.value." + category + "." + value);
    }

}

