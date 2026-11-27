// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** 普通/特殊订单券：Shift 右键配送站以刷新订单。 */
public final class OrderTicketItem extends Item {
    private final boolean special;

    public OrderTicketItem(boolean special, Properties properties) {
        super(properties);
        this.special = special;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos clicked = context.getClickedPos();
        ItemStack held = context.getItemInHand();
        boolean refreshed;
        if (level.getBlockState(clicked).is(GeneratedMod.DISPATCH_STATION.get())) {
            if (special) {
                player.displayClientMessage(Component.translatable("message.create_aerofreight.special_ticket_player_only")
                        .withStyle(ChatFormatting.RED), false);
                return InteractionResult.CONSUME;
            }
            BlockPos station = DispatchStationBlock.stationAnchor(level, clicked);
            refreshed = StationWorldData.get(level).refreshWithTicket(level, station, false);
        } else if (level.getBlockState(clicked).is(GeneratedMod.PLAYER_DISPATCH_STATION.get())) {
            if (PlayerDispatchStationBlock.isOnPhysicalStructure(level, clicked)) {
                PlayerDispatchStationBlock.denyPhysicalStructure(player);
                return InteractionResult.CONSUME;
            }
            PlayerStationData data = PlayerStationData.get(level);
            refreshed = data.refreshWithTicket(level, clicked, special);
        } else {
            return InteractionResult.PASS;
        }
        if (refreshed) {
            held.shrink(1);
            if (!special) FreightAdvancements.trigger(serverPlayer, FreightAdvancements.Action.REFRESH_NORMAL_ORDER);
            player.displayClientMessage(Component.translatable("message.create_aerofreight.ticket_order_refreshed"), false);
        } else if (special) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.no_special_orders")
                    .withStyle(ChatFormatting.RED), false);
        } else {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.ticket_order_refresh_failed"), false);
        }
        return InteractionResult.CONSUME;
    }
}
