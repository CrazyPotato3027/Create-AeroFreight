// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import cn.blockforge.generated.createareofreight.block.PrivateRedstoneEntity;
import cn.blockforge.generated.createareofreight.block.PrivateControllerMenu;
import cn.blockforge.generated.createareofreight.block.PrivateControllerLecternEntity;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.foundation.item.ItemHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class PrivateControllerItem extends Item {
    public static final int BUTTONS = 6;
    private static Consumer<InteractionHand> clientToggle = ignored -> {};
    private static BiConsumer<net.minecraft.core.BlockPos, InteractionHand> clientCopy = (pos, hand) -> {};

    public PrivateControllerItem(Properties properties) { super(properties); }

    public static void setClientToggle(Consumer<InteractionHand> handler) { clientToggle = handler; }
    public static void setClientCopy(BiConsumer<net.minecraft.core.BlockPos, InteractionHand> handler) { clientCopy = handler; }
    public static void copyToTypewriter(net.minecraft.core.BlockPos pos, InteractionHand hand) { clientCopy.accept(pos, hand); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer server) PrivateControllerMenu.open(server, hand, null);
            return InteractionResultHolder.consume(stack);
        }
        if (level.isClientSide) clientToggle.accept(hand);
        player.getCooldowns().addCooldown(this, 2);
        // A consumed use resets the first-person equip height before the controller raises.
        return InteractionResultHolder.pass(stack);
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        Player player = context.getPlayer();
        if (player != null && !player.isShiftKeyDown() && player.mayBuild()
                && !player.isSpectator() && state.is(Blocks.LECTERN) && !state.getValue(LecternBlock.HAS_BOOK)) {
            if (player instanceof ServerPlayer server && level.setBlockAndUpdate(pos, PrivateRedstone.LECTERN.get()
                    .defaultBlockState().setValue(LecternBlock.FACING, state.getValue(LecternBlock.FACING))
                    .setValue(LecternBlock.POWERED, state.getValue(LecternBlock.POWERED)))
                    && level.getBlockEntity(pos) instanceof PrivateControllerLecternEntity lectern) {
                lectern.mount(server, stack);
                if (!player.isCreative()) stack.shrink(1);
                AllSoundEvents.CONTROLLER_PUT.playOnServer(level, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player == null || !player.isShiftKeyDown()
                || !(level.getBlockEntity(pos) instanceof PrivateRedstoneEntity entity)
                || !entity.receives()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server && entity.accessible(server)) {
            PrivateControllerMenu.open(server, context.getHand(), entity);
        }
        return InteractionResult.CONSUME;
    }

    public static ItemStackHandler frequencies(ItemStack stack) {
        var slots = new ItemStackHandler(BUTTONS * 2);
        ItemHelper.fillItemStackHandler(stack.getOrDefault(AllDataComponents.LINKED_CONTROLLER_ITEMS, ItemContainerContents.EMPTY), slots);
        return slots;
    }

    public static void saveFrequencies(ItemStack stack, ItemStackHandler slots) {
        var items = new ArrayList<ItemStack>(slots.getSlots());
        for (int i = 0; i < slots.getSlots(); i++) items.add(slots.getStackInSlot(i).copy());
        stack.set(AllDataComponents.LINKED_CONTROLLER_ITEMS, ItemContainerContents.fromItems(items));
    }
}
