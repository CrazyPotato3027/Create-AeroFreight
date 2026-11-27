// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.*;
import cn.blockforge.generated.createareofreight.block.*;
import cn.blockforge.generated.createareofreight.application.station.*;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("create_aerofreight")
@PrefixGameTestTemplate(false)
public final class WildStationRuntimeGameTests {
 @GameTest(template="empty",timeoutTicks=35)
 public static void cargoTemplatePoolFiltersAtSourceCore(GameTestHelper helper) {
  var level=helper.getLevel();
  var core=helper.absolutePos(new BlockPos(0,2,0));
  var actualBiome=level.getBiome(core).unwrapKey().orElseThrow().location();
  var dimension=level.dimension().location();
  var config=CargoPlacementConfig.FILES;
  var old=config.get();
  try {
   config.set(java.util.List.of("small.nbt|dimensions="+dimension+"|biomes=example:unavailable",
     "medium.nbt|dimensions="+dimension+",example:sky|biomes="+actualBiome,
     "large.nbt|dimensions=example:sky", "d2_l3.nbt|dimensions=example:sky", "modifier/d2_l3.nbt|dimensions=example:sky"));
   var allowed=CargoPlacementConfig.atStation(level,core);
   helper.assertTrue(!allowed.test("small.nbt") && allowed.test("medium.nbt") && !allowed.test("large.nbt")
     && allowed.test("modifier/d2_l3.nbt") && !allowed.test("d2_l3.nbt"),"the source core must satisfy both filters, except for modifier cargo");
   helper.assertTrue(CargoPlacementConfig.configuredRows().size()==4
     && CargoPlacementConfig.entryKey("modifier/d2_l3.nbt|dimensions=example:sky").isEmpty(),"old modifier settings must be ignored and left out of the editor");
   var pool=FreightOrdersConfig.parseEntry("pool|chance=1|templates=small.nbt@100,medium.nbt@1");
   var fixed=FreightOrdersConfig.parseEntry("fixed|chance=1|template=small.nbt");
   var implicit=FreightOrdersConfig.parseEntry("implicit|chance=1|size=1x1x1");
   helper.assertTrue(pool!=null && "medium.nbt".equals(pool.resolveCargoTemplate(level.random,null,allowed).file()),
     "the blocked high-weight cargo template must be skipped before the draw");
   helper.assertTrue(fixed!=null && fixed.resolveCargoTemplate(level.random,null,allowed)==null
     && implicit!=null && implicit.resolveCargoTemplate(level.random,null,allowed)==null,
     "fixed and default-size cargo may not bypass the same source filter");
   helper.assertTrue(CargoPlacementConfig.entryKey("../escape.nbt|biomes=minecraft:plains").isEmpty()
     && CargoPlacementConfig.entryKey("small.nbt|dimensions=#minecraft:is_ocean").isEmpty(),"malformed rules must be rejected");
  } finally {config.set(old);}
  helper.succeed();
 }
 @GameTest(template="empty",timeoutTicks=35)
 public static void stationConfigExclusionCanBeReversed(GameTestHelper helper) {
  var level=helper.getLevel();
  var core=new BlockPos(400_008,72,-400_008);
  var start=new net.minecraft.world.level.ChunkPos(core);
  var data=new StationWorldData();
  data.registerPredictedStation(level,core,start);
  data.completePredictedValidation(level,core,start,StationWorldData.StationState.EXCLUDED_BY_CONFIGURATION);
  helper.assertTrue(!data.isOrderDestination(core) && data.excludedByStationConfig(core),
    "excluded predictions must stop issuing orders and remain recognizable by accepted orders");
  var reloaded=StationWorldData.load(data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
  helper.assertTrue(reloaded.excludedByStationConfig(core),"an excluded destination must remain visible to old orders after restart");
  reloaded.registerPredictedStation(level,core,start);
  helper.assertTrue(reloaded.isOrderDestination(core) && !reloaded.excludedByStationConfig(core),
    "a relaxed rule must be able to restore the old candidate");
  reloaded.registerStation(level,core);
  reloaded.completePredictedValidation(level,core,start,StationWorldData.StationState.EXCLUDED_BY_CONFIGURATION);
  helper.assertTrue(reloaded.isConfirmedStation(core),"a stale validation result must leave confirmed stations alone");
  helper.succeed();
 }
 @GameTest(template="empty",timeoutTicks=35)
 public static void stationTemplateCanMatchMultipleDimensionsAndBiomes(GameTestHelper helper) {
  var entry=WildStationStructureConfig.parse("default.nbt|dimensions=minecraft:overworld,minecraft:the_end"
    +"|biomes=minecraft:plains,#minecraft:is_ocean,minecraft:end_highlands");
  var level=helper.getLevel();
  var biomes=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
  var plains=biomes.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS);
  var ocean=biomes.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.OCEAN);
  var end=biomes.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.END_HIGHLANDS);
  var nether=biomes.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.NETHER_WASTES);
  helper.assertTrue(entry!=null && entry.allowsDimension(net.minecraft.world.level.Level.OVERWORLD.location(),true)
    && entry.allowsDimension(net.minecraft.world.level.Level.END.location(),true)
    && !entry.allowsDimension(net.minecraft.world.level.Level.NETHER.location(),true),"incorrect dimension whitelist");
  helper.assertTrue(entry.allowsBiome(plains,true) && entry.allowsBiome(ocean,true)
    && entry.allowsBiome(end,true) && !entry.allowsBiome(nether,true),"biome IDs and tags must match independently");
  var old=WildStationStructureConfig.parse("default.nbt|chance=1");
  helper.assertTrue(old!=null && old.allowsBiome(plains,true) && !old.allowsBiome(end,true)
    && !old.allowsDimension(net.minecraft.world.level.Level.END.location(),true),"legacy default must stay in the overworld");
  helper.assertTrue(WildStationStructureConfig.parse("default.nbt|dimensions=#minecraft:the_end")==null,
    "dimension tags must fail validation");
  var structure=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
    .get(GeneratedMod.id("freight_station_network"));
  helper.assertTrue(structure!=null && structure.biomes().contains(end) && structure.biomes().contains(ocean),
    "the registered worldgen structure must let the template's rule inspect any dimension's biomes");
  var config=WildStationStructureConfig.STRUCTURES;
  var previous=config.get();
  try {
   config.set(java.util.List.of("default.nbt|dimensions=minecraft:overworld,minecraft:the_end|biomes=minecraft:plains"));
   var flat=new net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings(java.util.Optional.empty(),plains,java.util.List.of());
   flat.getLayersInfo().add(new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(32,net.minecraft.world.level.block.Blocks.STONE));
   flat.updateLayers();
   var generator=new net.minecraft.world.level.levelgen.FlatLevelSource(flat);
   for (var dimension : java.util.List.of(net.minecraft.world.level.Level.OVERWORLD,
     net.minecraft.world.level.Level.END,net.minecraft.world.level.Level.NETHER)) {
    var world=java.util.Objects.requireNonNull(level.getServer().getLevel(dimension));
    var candidate=new net.minecraft.world.level.ChunkPos(13,18);
    var proto=new net.minecraft.world.level.chunk.ProtoChunk(candidate,net.minecraft.world.level.chunk.UpgradeData.EMPTY,world,biomes,null);
    var context=new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(world.registryAccess(),
      generator,generator.getBiomeSource(),world.getChunkSource().randomState(),world.getStructureManager(),world.getSeed(),
      candidate,proto,structure.biomes()::contains);
    boolean createsStart=structure.findValidGenerationPoint(context).isPresent();
    helper.assertTrue(createsStart!=dimension.equals(net.minecraft.world.level.Level.NETHER),
      "structure planning must read the ProtoChunk's real dimension even when all three biome sources match: "+dimension.location());
   }
  } finally {config.set(previous);}
  helper.succeed();
 }
 @GameTest(template="empty",timeoutTicks=240)
 public static void dormantStationDoesNotStartOrders(GameTestHelper helper) {
  var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(0,2,0));
  StationWorldData isolated=new StationWorldData();
  helper.assertTrue(isolated.registerCompatGeneratedStation(level,pos),"physical registration failed");
  helper.assertTrue(isolated.isOrderDestination(pos) && !isolated.ordersActivated(pos),"dormant station lost receiver eligibility");
  helper.runAfterDelay(40,()->{
   for(int i=0;i<10000;i++) isolated.tick(level);
   helper.assertTrue(isolated.ordersAt(pos,level.getGameTime()).isEmpty() && !isolated.ordersActivated(pos),"unvisited station created outgoing orders");
   var reload=StationWorldData.load(isolated.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
   helper.assertTrue(!reload.ordersActivated(pos) && reload.isOrderDestination(pos),"dormant state lost after save/load");helper.succeed();
  });
 }
 @GameTest(template="empty",timeoutTicks=240)
 public static void actualMenuAccessActivatesOnlyOnce(GameTestHelper helper) {
  var level=helper.getLevel();var core=helper.absolutePos(new BlockPos(0,2,0));
  level.setBlock(core,GeneratedMod.DISPATCH_STATION.get().defaultBlockState(),Block.UPDATE_ALL);
  var data=StationWorldData.get(level);data.registerStation(level,core);
  data.registerStation(level,core.offset(1500,0,0));
  helper.assertTrue(!data.ordersActivated(core),"placing a core activated orders");
  // Use the real ServerPlayer menu implementation with NeoForge's no-op test transport.
  // A vanilla mock login has no mod-channel handshake and triggers unrelated addon sync failures.
  var player=new net.minecraft.server.level.ServerPlayer(level.getServer(),level,
   new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"station-gui-test"),
   net.minecraft.server.level.ClientInformation.createDefault());
  player.connection=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level).connection;
  var transport=new io.netty.channel.embedded.EmbeddedChannel(player.connection.getConnection());
  net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(player.connection.getConnection());
  player.setPos(core.getX()+.5,core.getY()+1,core.getZ()+.5);
  DispatchStationBlock.openMenu(player,core,false);
  helper.assertTrue(data.initialOrdersPending(core),"actual GUI opening did not start deferred initialization");
  var before=data.save(new CompoundTag(),level.registryAccess());
  DispatchStationBlock.openMenu(player,core,false);
  var after=data.save(new CompoundTag(),level.registryAccess());
  helper.assertTrue(before.equals(after),"repeated GUI access changed initial target or timers");
  for(int tick=1;tick<=99;tick++) helper.runAfterDelay(tick,()->player.containerMenu.broadcastChanges());
  helper.runAfterDelay(100,()->{
   helper.assertTrue(data.ordersActivated(core) && !data.ordersAt(core,level.getGameTime()).isEmpty(),"deferred initial orders never arrived");
   helper.assertTrue(!data.ordersActivated(core.offset(1500,0,0)),"destination candidate activated without access");
   helper.assertTrue(player.containerMenu instanceof DispatchStationMenu,"initial-order update lost the open menu");
   var menu=(DispatchStationMenu)player.containerMenu;
   helper.assertTrue(!menu.orders().isEmpty(),"open GUI did not receive new orders");
   var snapshot=data.save(new CompoundTag(),level.registryAccess());
   var reload=StationWorldData.load(snapshot,level.registryAccess());
   helper.assertTrue(reload.ordersActivated(core),"activated state did not survive save/load");
   player.closeContainer();transport.finishAndReleaseAll();helper.succeed();
  });
 }
 @GameTest(template="empty",timeoutTicks=80)
 public static void preparedEdgesSurviveSplitChunkPlacement(GameTestHelper helper) {
  var level=helper.getLevel();var base=helper.absolutePos(BlockPos.ZERO);
  BlockPos origin=new BlockPos((base.getX()>>4)*16,base.getY()+3,(base.getZ()>>4)*16+4);
  level.getChunk(origin.getX()>>4,origin.getZ()>>4);level.getChunk((origin.getX()>>4)+1,origin.getZ()>>4);
  CompoundTag root=new CompoundTag();root.put("size",coords(17,1,1));ListTag palette=new ListTag();CompoundTag state=new CompoundTag();state.putString("Name","create_aerofreight:freight_platform");palette.add(state);root.put("palette",palette);
  ListTag blocks=new ListTag();for(int x:new int[]{15,16}){CompoundTag b=new CompoundTag();b.put("pos",coords(x,0,0));b.putInt("state",0);blocks.add(b);}root.put("blocks",blocks);root.putInt("DataVersion",3955);
  var prepared=StationTemplateEdges.prepare(root);StructureTemplate template=new StructureTemplate();
  template.load(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK),prepared.root());
  for(int part=0;part<2;part++){
   int x=origin.getX()+part*16;
   var settings=new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true)
    .setBoundingBox(new BoundingBox(x,level.getMinBuildHeight(),origin.getZ()-4,x+15,level.getMaxBuildHeight()-1,origin.getZ()+11));
   helper.assertTrue(template.placeInWorld(level,origin,origin,settings,level.random,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"split placement failed");
  }
  BlockPos left=origin.offset(15,0,0),right=left.east();
  helper.assertTrue(!level.getBlockState(left).getValue(FreightPlatformBlock.EAST) && !level.getBlockState(right).getValue(FreightPlatformBlock.WEST),"NBT internal edges were lost across chunks");
  BlockPos outside=left.west();level.setBlock(outside,GeneratedMod.FREIGHT_PLATFORM.get().defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
  var refresh=new StationPlatformRefresh(left.getY());refresh.includePoint(left);refresh.includePoint(outside);
  refresh.step(new LoadedStationBlocks(level),new StationWorkBudget(100_000_000L,2,512,128),level.getGameTime(),64);
  helper.assertTrue(!level.getBlockState(outside).getValue(FreightPlatformBlock.EAST),"external platform edge not joined");
  helper.succeed();
 }
 @GameTest(template="empty",timeoutTicks=240)
 public static void initialGrantIsFiniteWhenOrdersAreRemoved(GameTestHelper helper) {
  var level=helper.getLevel();var core=helper.absolutePos(new BlockPos(0,2,0));
  level.setBlock(core,GeneratedMod.DISPATCH_STATION.get().defaultBlockState(),Block.UPDATE_ALL);
  var data=new StationWorldData();data.registerCompatGeneratedStation(level,core);
  data.registerCompatGeneratedStation(level,core.offset(1500,0,0));
  data.onOrdersGuiOpened(level,core);
  for(int i=1;i<=8;i++) helper.runAfterDelay(i*20,()->{
   data.tick(level);
   for(var order:data.ordersAt(core,level.getGameTime()))data.removeOrder(core,order.id());
  });
  helper.runAfterDelay(180,()->{
   helper.assertTrue(!data.initialOrdersPending(core) && data.ordersAt(core,level.getGameTime()).isEmpty(),"initial batch was replenished after removal");
   var tag=data.save(new CompoundTag(),level.registryAccess());var record=tag.getList("Stations",Tag.TAG_COMPOUND).getCompound(0);
   helper.assertTrue(record.getInt("InitialOrdersCreated")==record.getInt("InitialOrderTarget"),"initial grant counter incorrect");
   var reload=StationWorldData.load(tag,level.registryAccess());reload.onOrdersGuiOpened(level,core);
   helper.assertTrue(!reload.initialOrdersPending(core),"restart/reopen granted another initial batch");helper.succeed();
  });
 }
 static ListTag coords(int x,int y,int z){ListTag p=new ListTag();p.add(IntTag.valueOf(x));p.add(IntTag.valueOf(y));p.add(IntTag.valueOf(z));return p;}
}
