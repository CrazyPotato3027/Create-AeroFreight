// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Matches the six rotations used by the exported north-facing models. */
public final class TractorFacing {
    private TractorFacing() {}

    public static Direction right(Direction front) {
        return front.getAxis() == Direction.Axis.Y ? Direction.EAST : front.getClockWise();
    }

    public static BlockState turn(BlockState state, Direction clickedFace) {
        Direction front = state.getValue(BlockStateProperties.FACING);
        if (front.getAxis() == clickedFace.getAxis()) return state;
        return state.setValue(BlockStateProperties.FACING, front.getClockWise(clickedFace.getAxis()));
    }
}
