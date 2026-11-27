// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.api.event.CargoGenerationReason;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 货柜结构方块：本体是普通方块，因此可以被 Create Aeronautics 物理结构整体搬运。 */
public class CargoStructureBlock extends Block {
    private final int width;
    private final int height;
    private final int length;
    private final boolean orderCargo;

    public CargoStructureBlock(int width, int height, int length, boolean orderCargo,
                               BlockBehaviour.Properties properties) {
        super(properties);
        this.width = width;
        this.height = height;
        this.length = length;
        this.orderCargo = orderCargo;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int length() {
        return length;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (orderCargo && level instanceof ServerLevel serverLevel
                && placer instanceof net.minecraft.server.level.ServerPlayer player) {
            var cargo = CargoAssembly.place(level, pos, player, width, height, length,
                    cn.blockforge.generated.createareofreight.GeneratedMod.cargoCore(width, height, length).defaultBlockState(),
                    cn.blockforge.generated.createareofreight.GeneratedMod.CARGO_FRAME.get().defaultBlockState(),
                    cn.blockforge.generated.createareofreight.GeneratedMod.cargoShell(width, height, length).defaultBlockState());
            if (cargo != null) {
                FreightLifecycleEvents.postCargoGenerated(serverLevel, cargo, player,
                        width, height, length, CargoGenerationReason.BLOCK_PLACEMENT);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_help"), false);
        return InteractionResult.SUCCESS;
    }
}
