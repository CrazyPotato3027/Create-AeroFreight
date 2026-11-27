// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import cn.blockforge.generated.createareofreight.application.station.StationPlatformRefresh;
import cn.blockforge.generated.createareofreight.block.FreightPlatformBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Main-thread adapter: getChunkNow never starts a load and never waits for chunk generation. */
public final class LoadedStationBlocks implements StationPlatformRefresh.Access {
    private final ServerLevel level;
    public LoadedStationBlocks(ServerLevel level) { this.level = level; }

    @Override public BlockState read(BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(pos);
    }
    @Override public boolean isPlatform(BlockState state) {
        return state.getBlock() instanceof FreightPlatformBlock;
    }
    @Override public BlockState edges(BlockState state, boolean north, boolean south, boolean east, boolean west) {
        return state.setValue(FreightPlatformBlock.NORTH, north).setValue(FreightPlatformBlock.SOUTH, south)
                .setValue(FreightPlatformBlock.EAST, east).setValue(FreightPlatformBlock.WEST, west);
    }
    @Override public void write(BlockPos pos, BlockState state) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return;
        // These properties affect only platform edging, not light, opacity, entities or block identity.
        BlockState old = chunk.setBlockState(pos, state, false);
        if (old != null) level.sendBlockUpdated(pos, old, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
