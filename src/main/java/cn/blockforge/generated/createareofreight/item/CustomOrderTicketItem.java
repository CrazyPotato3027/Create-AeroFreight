// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.SpecialFreightOrdersConfig;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock;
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

/** 可从特殊模板列表中精确绑定一单的创造模式订单券。 */
public final class CustomOrderTicketItem extends Item {
    public CustomOrderTicketItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static String templateId(ItemStack stack) {
        return stack.is(GeneratedMod.CUSTOM_ORDER_TICKET.get())
                ? stack.get(GeneratedMod.CUSTOM_ORDER_TEMPLATE.get()) : null;
    }

    public static boolean isBound(ItemStack stack) {
        String templateId = templateId(stack);
        return templateId != null && !templateId.isBlank();
    }

    public static boolean bind(ServerPlayer player, InteractionHand hand, String templateId) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(GeneratedMod.CUSTOM_ORDER_TICKET.get()) || isBound(stack)) return false;
        boolean exists = SpecialFreightOrdersConfig.templates().stream()
                .anyMatch(template -> template.id().equals(templateId));
        if (!exists) return false;
        stack.set(GeneratedMod.CUSTOM_ORDER_TEMPLATE.get(), templateId);
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isBound(stack)) return InteractionResultHolder.pass(stack);
        if (level instanceof ServerLevel && player instanceof ServerPlayer serverPlayer) {
            CustomOrderTicketMenu.open(serverPlayer, hand, 0);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null || !player.isSecondaryUseActive() || !isBound(stack)) return InteractionResult.PASS;
        if (!context.getLevel().getBlockState(context.getClickedPos())
                .is(GeneratedMod.PLAYER_DISPATCH_STATION.get())) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos stationPos = context.getClickedPos();
        if (PlayerDispatchStationBlock.isOnPhysicalStructure(level, stationPos)) {
            PlayerDispatchStationBlock.denyPhysicalStructure(player);
            return InteractionResult.CONSUME;
        }
        boolean refreshed = PlayerStationData.get(level).refreshWithCustomTicket(
                level, stationPos, templateId(stack));
        if (refreshed) {
            stack.shrink(1);
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.custom_ticket_refreshed"), false);
        } else {
            player.displayClientMessage(Component.translatable(
                    "message.create_aerofreight.custom_ticket_refresh_failed")
                    .withStyle(ChatFormatting.RED), false);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isBound(stack) || super.isFoil(stack);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        String id = templateId(stack);
        if (id == null || id.isBlank()) {
            tooltip.add(Component.translatable("tooltip.create_aerofreight.custom_ticket.unbound")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.create_aerofreight.custom_ticket.hold_shift",
                            Component.literal("Shift").withStyle(ChatFormatting.YELLOW))
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        var display = cn.blockforge.generated.createareofreight.client.ServerDisplayState.current();
        var template = display == null ? null : display.templates().get(id);
        tooltip.add(Component.translatable("tooltip.create_aerofreight.custom_ticket.template", id)
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (display == null) return;
        if (template == null) {
            tooltip.add(Component.translatable("tooltip.create_aerofreight.custom_ticket.missing")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        tooltip.add(Component.translatable("tooltip.create_aerofreight.custom_ticket.cargo", cn.blockforge.generated.createareofreight.BuiltinFreightNames.cargoComponent(template.cargoType()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.create_aerofreight.custom_ticket.size",
                        template.randomSize() ? Component.translatable("screen.create_aerofreight.custom_ticket.random")
                                : Component.literal(template.width() + "×" + template.height() + "×" + template.length()))
                .withStyle(ChatFormatting.GRAY));
        if (template.fixedDestination() != null) {
            tooltip.add(Component.translatable("tooltip.create_aerofreight.custom_ticket.destination",
                            template.fixedDestination().getX(), template.fixedDestination().getY(),
                            template.fixedDestination().getZ())
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
