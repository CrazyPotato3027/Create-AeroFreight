// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmAngleTarget;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

public final class NavigationChamberArmPoint extends ArmInteractionPoint {
    private NavigationChamberArmPoint(Type type, Level level, BlockPos pos, BlockState state) {
        super(type, level, pos, state);
        mode = Mode.TAKE;
    }

    @Override public Mode getMode() { return Mode.TAKE; }
    @Override public void cycleMode() {}

    @Override
    protected Vec3 getInteractionPositionVector() {
        return Vec3.atLowerCornerOf(pos).add(0.5, NavigationChamberBlock.OUTPUT_HEIGHT, 0.5);
    }

    @Override
    public ArmAngleTarget getTargetAngles(BlockPos arm, boolean ceiling) {
        if (cachedAngles == null) {
            Direction side = Direction.getNearest(arm.getX() - pos.getX(), 0, arm.getZ() - pos.getZ());
            if (side.getAxis().isVertical()) side = Direction.NORTH;
            cachedAngles = new ArmAngleTarget(arm, getInteractionPositionVector(), side.getOpposite(), ceiling);
        }
        return cachedAngles;
    }

    @Override
    protected @Nullable IItemHandler getHandler(ArmBlockEntity arm) {
        return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof NavigationChamberBlockEntity chamber
                ? chamber.itemHandler(Direction.DOWN) : null;
    }

    public static final class Type extends ArmInteractionPointType {
        @Override
        public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return state.is(GeneratedMod.NAVIGATION_CHAMBER.get());
        }

        @Override
        public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new NavigationChamberArmPoint(this, level, pos, state);
        }
    }
}
