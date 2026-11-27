// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.context.UseOnContext;

/** 右键打开玩家当前承接订单的货运清单 GUI。 */
public final class FreightManifestItem extends Item {
    public FreightManifestItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            FreightManifestMenu.openFor(serverPlayer);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || !isBlazeBurner(level, pos)) {
            return InteractionResult.PASS;
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof BlazeBurnerFreightAccess burner)) {
            return InteractionResult.PASS;
        }

        if (player.isSecondaryUseActive()) {
            boolean newlyBound = !burner.createAeroFreight$isManifestKeeper();
            if (newlyBound) {
                burner.createAeroFreight$setManifestKeeper(true);
                if (!level.isClientSide()) {
                    // 绑定是一次性操作；货运清单作为连接凭证被消耗，不弹出聊天提示。
                    context.getItemInHand().shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        if (!burner.createAeroFreight$isManifestKeeper()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            FreightManifestMenu.openFor(serverPlayer);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static boolean isBlazeBurner(Level level, BlockPos pos) {
        ResourceLocation unlitId = ResourceLocation.fromNamespaceAndPath("create", "blaze_burner");
        ResourceLocation litId = ResourceLocation.fromNamespaceAndPath("create", "lit_blaze_burner");
        return level.getBlockState(pos).is(BuiltInRegistries.BLOCK.get(unlitId))
                || level.getBlockState(pos).is(BuiltInRegistries.BLOCK.get(litId));
    }
}
