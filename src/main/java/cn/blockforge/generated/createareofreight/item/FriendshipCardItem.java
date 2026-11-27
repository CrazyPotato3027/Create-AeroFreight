// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;

/** 记录一个玩家配送站坐标，Shift 右键自己的站点即可登记。 */
public final class FriendshipCardItem extends Item {
    public FriendshipCardItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static ItemStack create(ServerLevel level, BlockPos stationPos) {
        PlayerStationData.StationView station = PlayerStationData.get(level).stationAt(stationPos);
        ItemStack card = new ItemStack(GeneratedMod.FRIENDSHIP_CARD.get());
        CompoundTag tag = new CompoundTag();
        tag.putInt("StationX", stationPos.getX());
        tag.putInt("StationY", stationPos.getY());
        tag.putInt("StationZ", stationPos.getZ());
        if (station != null) tag.putUUID("Owner", station.owner());
        tag.putString("OwnerName", station == null ? "未知玩家" : PlayerStationData.get(level).stationOwnerName(level, stationPos));
        card.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(tag));
        return card;
    }

    public static CompoundTag data(ItemStack stack) {
        var custom = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return custom == null ? new CompoundTag() : custom.copyTag();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        if (!Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.create_aerofreight.friendship_card.hold_shift",
                    Component.literal("Shift").withStyle(ChatFormatting.YELLOW))
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }

        CompoundTag card = data(stack);
        if (!card.contains("StationX", Tag.TAG_INT)
                || !card.contains("StationY", Tag.TAG_INT)
                || !card.contains("StationZ", Tag.TAG_INT)) {
            tooltip.add(Component.translatable("tooltip.create_aerofreight.friendship_card.empty")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }

        String ownerName = card.getString("OwnerName");
        if (ownerName.isBlank()) {
            ownerName = Component.translatable("tooltip.create_aerofreight.friendship_card.unknown_owner").getString();
        }
        tooltip.add(Component.translatable("tooltip.create_aerofreight.friendship_card.owner", ownerName)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.create_aerofreight.friendship_card.station",
                        card.getInt("StationX"), card.getInt("StationY"), card.getInt("StationZ"))
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player actor = context.getPlayer();
        if (actor == null || !actor.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level) || !(actor instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos target = context.getClickedPos();
        if (!level.getBlockState(target).is(GeneratedMod.PLAYER_DISPATCH_STATION.get())) return InteractionResult.PASS;
        if (cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock.isOnPhysicalStructure(level, target)) {
            cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock.denyPhysicalStructure(player);
            return InteractionResult.CONSUME;
        }
        PlayerStationData data = PlayerStationData.get(level);
        if (!data.isOwner(target, player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.friend_station_owner_only")
                    .withStyle(ChatFormatting.RED), false);
            return InteractionResult.CONSUME;
        }
        CompoundTag card = data(context.getItemInHand());
        if (!card.contains("StationX")) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.friend_card_empty")
                    .withStyle(ChatFormatting.RED), false);
            return InteractionResult.CONSUME;
        }
        BlockPos friend = new BlockPos(card.getInt("StationX"), card.getInt("StationY"), card.getInt("StationZ"));
        if (friend.equals(target)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.friend_station_self"), false);
            return InteractionResult.CONSUME;
        }
        if (data.registerFriend(target, card.getUUID("Owner"), card.getString("OwnerName"), friend)) {
            FreightAdvancements.trigger(player, FreightAdvancements.Action.ADD_FRIEND_STATION);
            player.displayClientMessage(Component.translatable("message.create_aerofreight.friend_station_registered"), false);
        } else {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.friend_station_invalid"), false);
        }
        return InteractionResult.CONSUME;
    }
}
