// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.RouteStationData;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** 创造模式专用：让指定配送站立即补充一笔可接订单。 */
public final class OrderRefreshDebugToolItem extends Item {
    public OrderRefreshDebugToolItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (context.getPlayer() == null || !context.getPlayer().isCreative()) {
            return InteractionResult.PASS;
        }
        BlockPos clicked = context.getClickedPos();
        boolean dedicated = RouteDispatchStationBlock.isDedicatedLineStation(level.getBlockState(clicked));
        boolean refreshed;
        if (level.getBlockState(clicked).is(GeneratedMod.DISPATCH_STATION.get())) {
            refreshed = StationWorldData.get(level).forceGenerateOrder(level,
                    DispatchStationBlock.stationAnchor(level, clicked));
        } else if (RouteDispatchStationBlock.isPlayerStation(level.getBlockState(clicked))) {
            if (PlayerDispatchStationBlock.isOnPhysicalStructure(level, clicked)) {
                PlayerDispatchStationBlock.denyPhysicalStructure(context.getPlayer());
                return InteractionResult.CONSUME;
            }
            refreshed = dedicated
                    ? RouteStationData.get(level).forceGenerateOrders(level, clicked)
                    : PlayerStationData.get(level).forceGenerateOrder(level, clicked);
        } else {
            return InteractionResult.PASS;
        }
        String message = dedicated
                ? (refreshed ? "debug_dedicated_orders_refreshed" : "debug_dedicated_orders_failed")
                : (refreshed ? "debug_order_refreshed" : "debug_order_refresh_failed");
        context.getPlayer().displayClientMessage(Component.translatable("message.create_aerofreight." + message), false);
        return InteractionResult.SUCCESS;
    }
}
