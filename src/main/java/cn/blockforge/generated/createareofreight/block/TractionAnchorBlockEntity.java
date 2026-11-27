// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.TractorRuntime;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.List;

public final class TractionAnchorBlockEntity extends SmartBlockEntity implements BlockEntitySubLevelActor {
    private ServerSubLevel lastBody;
    private boolean lastPowered;
    private long lastTick = Long.MIN_VALUE;
    public TractionAnchorBlockEntity(BlockPos pos, BlockState state) { super(GeneratedMod.TRACTION_ANCHOR_BE.get(), pos, state); }
    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}
    @Override public void initialize() { super.initialize(); refreshProtection(); }
    @Override public void tick() {
        if (level == null || lastTick == level.getGameTime()) return;
        lastTick = level.getGameTime();
        super.tick();
        if (!level.isClientSide()) {
            boolean powered = level.hasNeighborSignal(worldPosition);
            if (powered != getBlockState().getValue(BlockStateProperties.POWERED))
                level.setBlock(worldPosition, getBlockState().setValue(BlockStateProperties.POWERED, powered), Block.UPDATE_ALL);
            refreshProtection();
        }
    }
    public void refreshProtection() {
        if (!(level instanceof ServerLevel server)) return;
        var containing = Sable.HELPER.getContaining(this);
        ServerSubLevel body = containing instanceof ServerSubLevel b ? b : null;
        boolean powered = getBlockState().getValue(BlockStateProperties.POWERED);
        if (body != lastBody || powered != lastPowered) {
            TractorRuntime.invalidateProtection(server, lastBody);
            TractorRuntime.invalidateProtection(server, body);
            lastBody = body; lastPowered = powered;
        }
    }
    @Override public void sable$tick(ServerSubLevel body) { tick(); }
    @Override public void remove() {
        if (level instanceof ServerLevel server) TractorRuntime.invalidateProtection(server, lastBody);
        lastBody = null;
        super.remove();
    }
}
