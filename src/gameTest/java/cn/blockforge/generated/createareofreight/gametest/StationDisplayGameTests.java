// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.*;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.StationDisplayRefresh;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("create_aerofreight")
@PrefixGameTestTemplate(false)
public final class StationDisplayGameTests {
    @GameTest(template="empty", timeoutTicks=420)
    public static void unchangedLinksStayIdleAndChangesCoalesce(GameTestHelper helper) {
        var level=helper.getLevel(); BlockPos core=helper.absolutePos(new BlockPos(900,4,900));
        // GameTestServer fast-forwards its own runner, so explicitly pump the production scheduler.
        helper.onEachTick(() -> StationDisplayRefresh.tick(level));
        prepare(level,core);var data=PlayerStationData.get(level);
        CountingLink likes=link(level,core.above(),Direction.UP,core.offset(3,0,0),true);
        CountingLink deliveries=link(level,core.east(),Direction.EAST,core.offset(4,0,0),false);
        CountingLink second=link(level,core.north(),Direction.NORTH,core.offset(5,0,0),true);
        helper.assertTrue(text(level,likes,0).equals("0"),"initial zero was not transmitted");
        helper.runAfterDelay(10,()->{
            int before=likes.calls, other=deliveries.calls, duplicate=second.calls;
            helper.runAfterDelay(220,()->{
                helper.assertTrue(likes.calls==before && deliveries.calls==other && second.calls==duplicate,
                        "unchanged counters still trigger Create transfer/pulse every second or periodic check");
                UUID id=data.displayCountersAt(core).stationId();
                data.addLike(core,id,UUID.randomUUID());data.addLike(core,id,UUID.randomUUID());
                StationDisplayRefresh.tick(level);
                helper.assertTrue(likes.calls==before+1 && second.calls==duplicate+1 && deliveries.calls==other,
                        "likes were not coalesced/per-link/per-metric");
                helper.assertTrue(text(level,likes,0).equals("2") && text(level,second,0).equals("2"),"second link missed shared source update");
                data.addSubmission(level,core,UUID.randomUUID(),"Test");StationDisplayRefresh.tick(level);
                helper.assertTrue(deliveries.calls==other+1 && text(level,deliveries,0).equals("1") && likes.calls==before+1,
                        "delivery event updated wrong counter");
                // Normal Create configuration update must bypass dedup, and update the cached fingerprint.
                likes.targetLine=1;likes.updateGatheredData();
                helper.assertTrue(text(level,likes,1).equals("2"),"target-line reconfiguration failed");
                int configured=likes.calls;StationDisplayRefresh.tick(level);
                helper.assertTrue(likes.calls==configured,"configuration update was redundantly resent");
                data.removeStation(level,core);releaseChunks(level,core);
                helper.succeed();
            });
        });
    }

    @GameTest(template="empty", timeoutTicks=420)
    public static void reloadBootstrapTargetReplacementAndCleanup(GameTestHelper helper) {
        var level=helper.getLevel();BlockPos core=helper.absolutePos(new BlockPos(1000,4,1000));
        helper.onEachTick(() -> StationDisplayRefresh.tick(level));
        prepare(level,core);CountingLink link=link(level,core.above(),Direction.UP,core.east(3),true);
        var source=link.activeSource;
        helper.assertTrue(!source.shouldPassiveReset(),"passive Create refresh still enabled");
        // Simulate chunk reload with no subsequent statistics event or configuration click.
        long chunk=new net.minecraft.world.level.ChunkPos(link.getBlockPos()).toLong();
        StationDisplayRefresh.chunkUnloaded(level,chunk);
        int before=link.calls;
        StationDisplayRefresh.chunkLoaded(level,level.getChunkAt(link.getBlockPos()));
        StationDisplayRefresh.tick(level);
        helper.assertTrue(link.calls==before+1 && text(level,link,0).equals("0"),"saved link did not bootstrap after reload");
        BlockPos target=link.getTargetPosition();
        level.setBlock(target,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        level.setBlock(target,Blocks.OAK_SIGN.defaultBlockState(),Block.UPDATE_CLIENTS);
        long began=level.getGameTime();
        helper.runAfterDelay(220,()->{
            StationDisplayRefresh.tick(level);
            helper.assertTrue(text(level,link,0).equals("0"),"unchanged value not restored to replacement target; calls="+link.calls
                    +" elapsed="+(level.getGameTime()-began)+" loaded="+level.hasChunkAt(link.getBlockPos()));
            int refreshed=link.calls;
            // No subscription is retained by an unloaded source chunk.
            StationDisplayRefresh.chunkUnloaded(level,chunk);
            var data=PlayerStationData.get(level);
            data.addLike(core,data.displayCountersAt(core).stationId(),UUID.randomUUID());
            StationDisplayRefresh.tick(level);
            helper.assertTrue(link.calls==refreshed,"unloaded subscription still received events");
            data.removeStation(level,core);releaseChunks(level,core);helper.succeed();
        });
    }

    static void prepare(ServerLevel level,BlockPos core){
        // These fixtures live outside the GameTest structure's tickets. Keep their chunks
        // loaded for the 200-tick idle checks instead of depending on chunk unload timing.
        ChunkPos center=new ChunkPos(core);
        for(int x=center.x-1;x<=center.x+1;x++) for(int z=center.z-1;z<=center.z+1;z++)
            level.setChunkForced(x,z,true);
        level.getChunkAt(core);level.getChunkAt(core.east(5));
        level.setBlock(core,GeneratedMod.PLAYER_DISPATCH_STATION.get().defaultBlockState(),Block.UPDATE_CLIENTS);
        PlayerStationData.get(level).registerStation(level,core,UUID.randomUUID());
    }
    static void releaseChunks(ServerLevel level,BlockPos core){
        ChunkPos center=new ChunkPos(core);
        for(int x=center.x-1;x<=center.x+1;x++) for(int z=center.z-1;z<=center.z+1;z++)
            level.setChunkForced(x,z,false);
    }
    static CountingLink link(ServerLevel level,BlockPos pos,Direction facing,BlockPos target,boolean likes){
        level.getChunkAt(pos);
        level.setBlock(target,Blocks.OAK_SIGN.defaultBlockState(),Block.UPDATE_CLIENTS);
        BlockState state=AllBlocks.DISPLAY_LINK.getDefaultState().setValue(BlockStateProperties.FACING,facing);
        level.setBlock(pos,state,Block.UPDATE_CLIENTS);
        CountingLink link=new CountingLink(pos,state);level.setBlockEntity(link);
        link.activeSource=DisplaySource.get(ResourceLocation.fromNamespaceAndPath("create_aerofreight",likes?"station_likes":"station_deliveries"));
        link.target(target);link.updateGatheredData();return link;
    }
    static String text(ServerLevel level,CountingLink link,int line){
        return ((SignBlockEntity)level.getBlockEntity(link.getTargetPosition())).getFrontText().getMessage(line,false).getString();
    }
    static final class CountingLink extends DisplayLinkBlockEntity {
        int calls;
        CountingLink(BlockPos pos,BlockState state){super(AllBlockEntityTypes.DISPLAY_LINK.get(),pos,state);}
        @Override public void updateGatheredData(){calls++;super.updateGatheredData();}
    }
}
