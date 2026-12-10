// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.infrastructure.config.TemplateDirectories;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

@GameTestHolder("create_aerofreight")
@PrefixGameTestTemplate(false)
public final class LoadingOptimizationGameTests {
 @GameTest(template="empty",timeoutTicks=160)
 public static void cachedPlatformGeometryStillFindsDamage(GameTestHelper helper) throws Exception {
  var level=helper.getLevel();BlockPos core=helper.absolutePos(new BlockPos(0,3,0));
  var data=new PlayerStationData();data.registerStation(level,core,UUID.randomUUID());
  Class<?> recordClass=Class.forName(PlayerStationData.class.getName()+"$StationRecord");
  Class<?> platformClass=Class.forName(PlayerStationData.class.getName()+"$PlatformRecord");
  var lookup=PlayerStationData.class.getDeclaredMethod("recordAt",BlockPos.class);lookup.setAccessible(true);
  Object record=lookup.invoke(data,core);var field=recordClass.getDeclaredField("platforms");field.setAccessible(true);
  @SuppressWarnings("unchecked") List<Object> platforms=(List<Object>)field.get(record);
  var ctor=platformClass.getDeclaredConstructor(List.class,int.class,boolean.class,boolean.class);ctor.setAccessible(true);
  var index = PlayerStationData.class.getDeclaredMethod("indexPlatformChunks", recordClass);
  index.setAccessible(true);
  var chunks = platformClass.getDeclaredField("chunks");
  chunks.setAccessible(true);
  var connected = platformClass.getDeclaredField("connected");
  connected.setAccessible(true);
  level.setBlock(core, GeneratedMod.PLAYER_DISPATCH_STATION.get().defaultBlockState(), Block.UPDATE_ALL);
  long coreChunk = new ChunkPos(core).toLong();
  List<BlockPos> floor = List.of(core.below(), core.below().east(), core.below().east(2));
  for (var pos : floor) level.setBlock(pos, GeneratedMod.FREIGHT_PLATFORM.get().defaultBlockState(), Block.UPDATE_ALL);
  Object platform = ctor.newInstance(floor, 1, true, true);
  platforms.add(platform);
  index.invoke(data, record);
  helper.assertTrue((boolean) connected.get(platform), "connected platform cached as disconnected");
  helper.assertTrue(((List<?>) chunks.get(platform)).size() <= 2, "chunk list was not deduplicated");
  data.platformChunkLoaded(coreChunk);
  data.tickPlatformIntegrity(level);
  helper.assertTrue(platforms.size() == 1, "chunk load removed an intact platform");

  level.setBlock(floor.get(1), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
  data.tickPlatformIntegrity(level);
  helper.assertTrue(platforms.size() == 1, "isolated queue unexpectedly rechecked without a notification");
  helper.assertTrue(!data.isLivePlatformBlock(level, floor.get(1)), "cargo operation accepted a missing block");
  data.tickPlatformIntegrity(level);
  helper.assertTrue(platforms.isEmpty(), "observed block loss did not invalidate the snapshot");

  Object disconnected = ctor.newInstance(List.of(floor.getFirst(), floor.getLast()), 1, true, true);
  platforms.add(disconnected);
  index.invoke(data, record);
  data.platformChunkLoaded(coreChunk);
  data.tickPlatformIntegrity(level);
  helper.assertTrue(!(boolean) connected.get(disconnected) && platforms.isEmpty(), "disconnected legacy record accepted");

  BlockPos distant = new BlockPos(30000000, core.getY() - 1, 30000000);
  Object unseen = ctor.newInstance(List.of(distant), 1, true, true);
  platforms.add(unseen);
  index.invoke(data, record);
  data.platformChunkLoaded(coreChunk);
  data.tickPlatformIntegrity(level);
  helper.assertTrue(platforms.size() == 1, "unloaded platform was treated as damage");
  helper.assertTrue(!level.hasChunkAt(distant), "integrity check loaded a distant chunk");
  // Old data has no cache tags: loading must rebuild both derived fields.
  var reloaded = PlayerStationData.load(data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
  Object restored = lookup.invoke(reloaded, core);
  Object restoredPlatform = ((List<?>) field.get(restored)).getFirst();
  helper.assertTrue((boolean) connected.get(restoredPlatform) && ((List<?>) chunks.get(restoredPlatform)).size() == 1,
          "geometry cache did not rebuild from old-format data");
  helper.succeed();
 }
 @GameTest(template="empty",timeoutTicks=200)
 public static void indexedTemplateMatchesVanillaAcrossChunks(GameTestHelper helper) throws Exception {
  verifyTemplate(helper,fixture(),0);
 }

 @GameTest(template="empty",timeoutTicks=200)
 public static void smallTemplateFastPathMatchesVanilla(GameTestHelper helper) throws Exception {
  CompoundTag root=fixture();ListTag all=root.getList("blocks",Tag.TAG_COMPOUND),sparse=new ListTag();
  for(int i=0;i<150;i++)sparse.add(all.getCompound(i));
  sparse.add(all.getCompound(16*19+8));
  for(int i=all.size()-6;i<all.size();i++)sparse.add(all.getCompound(i));
  root.put("blocks",sparse);verifyTemplate(helper,root,256);
 }

 private static void verifyTemplate(GameTestHelper helper,CompoundTag raw,int shift) throws Exception {
  var level=helper.getLevel();var registry=level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
  CompoundTag root=StationTemplateEdges.prepare(raw).root(), original=root.copy();
  StructureTemplate vanilla=new StructureTemplate();vanilla.load(registry,root);
  var indexed=new ChunkedStationTemplate(root,registry);
  var base=helper.absolutePos(BlockPos.ZERO);
  BlockPos origin=new BlockPos((base.getX()>>4)*16+517+shift,base.getY()+3,(base.getZ()>>4)*16+515);
  List<BoundingBox> clips=new ArrayList<>();
  for(int x=origin.getX()>>4;x<=(origin.getX()+32)>>4;x++)for(int z=origin.getZ()>>4;z<=(origin.getZ()+18)>>4;z++) {
   level.getChunk(x,z);clips.add(new BoundingBox(x*16,level.getMinBuildHeight(),z*16,x*16+15,level.getMaxBuildHeight()-1,z*16+15));
  }
  int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
  for(var clip:clips) vanilla.placeInWorld(level,origin,origin,new StructurePlaceSettings().setBoundingBox(clip)
    .setKnownShape(true).setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING),
    net.minecraft.util.RandomSource.create(3027),flags);
  Map<BlockPos,BlockState> states=new HashMap<>();Map<BlockPos,CompoundTag> entities=new HashMap<>();
  for(BlockPos p:BlockPos.betweenClosed(origin,origin.offset(32,2,18))){
   states.put(p.immutable(),level.getBlockState(p));var entity=level.getBlockEntity(p);
   if(entity!=null)entities.put(p.immutable(),entity.saveWithoutMetadata(level.registryAccess()));
  }
  for(BlockPos p:states.keySet())level.setBlock(p,Blocks.AIR.defaultBlockState(),flags);
  Collections.reverse(clips);
  for(var clip:clips)helper.assertTrue(indexed.place(level,origin,clip,flags,net.minecraft.util.RandomSource.create(3027)),"indexed placement failed");
  for(var entry:states.entrySet()){
   helper.assertTrue(level.getBlockState(entry.getKey()).equals(entry.getValue()),"block state differs from vanilla at "+entry.getKey());
   var entity=level.getBlockEntity(entry.getKey());CompoundTag data=entity==null?null:entity.saveWithoutMetadata(level.registryAccess());
   helper.assertTrue(Objects.equals(data,entities.get(entry.getKey())),"block entity NBT changed at "+entry.getKey());
  }
  helper.assertTrue(root.equals(original),"slicing mutated shared NBT");helper.succeed();
 }

 @GameTest(template="empty",timeoutTicks=160)
 public static void templateFailureCacheReloadAndMergedRead(GameTestHelper helper) throws Exception {
  String file="loading-test-"+UUID.randomUUID()+".nbt";
  Path path=TemplateDirectories.wildStations().resolve(file);
  try {
   Files.createDirectories(path.getParent());Files.writeString(path,"invalid nbt");WildStationTemplateService.clearCache();
   helper.assertTrue(WildStationTemplateService.layout(file)==null,"bad file accepted");
   NbtIo.writeCompressed(fixture(),path);
   helper.assertTrue(WildStationTemplateService.layout(file)==null,"failure cache retried on every access");
   WildStationTemplateService.clearCache();
   try(var pool=Executors.newFixedThreadPool(4)){
    var start=new CountDownLatch(1);List<Future<WildStationTemplateService.Layout>> results=new ArrayList<>();
    for(int i=0;i<16;i++)results.add(pool.submit(()->{start.await();return WildStationTemplateService.layout(file);}));
    start.countDown();var first=results.getFirst().get(10,TimeUnit.SECONDS);
    helper.assertTrue(first!=null,"reload did not recover fixed file");
    for(var result:results)helper.assertTrue(result.get(10,TimeUnit.SECONDS)==first,"concurrent first read parsed duplicate layouts");
   }
  } finally {Files.deleteIfExists(path);WildStationTemplateService.clearCache();}
  helper.succeed();
 }

 @GameTest(template="empty",timeoutTicks=200)
 public static void registrationDoesNotWaitForDiscoveryWorker(GameTestHelper helper) throws Exception {
  var discovery=GeneratedMod.class.getDeclaredField("STATION_DISCOVERY_EXECUTOR");discovery.setAccessible(true);
  var registration=GeneratedMod.class.getDeclaredField("STATION_REGISTRATION_EXECUTOR");registration.setAccessible(true);
  Executor worker=(Executor)discovery.get(null), setup=(Executor)registration.get(null);
  CompletableFuture<Void> release=new CompletableFuture<Void>().completeOnTimeout(null,5,TimeUnit.SECONDS);
  CountDownLatch started=new CountDownLatch(1);
  worker.execute(()->{started.countDown();release.join();});
  CompletableFuture<Integer> prepared=CompletableFuture.supplyAsync(()->42,setup);
  helper.succeedWhen(()->{
   helper.assertTrue(started.getCount()==0,"discovery probe not started");
   helper.assertTrue(prepared.isDone(),"registration queued behind discovery");
   helper.assertTrue(!release.isDone(),"discovery probe released before independent registration completed");
   release.complete(null);
  });
 }

 @GameTest(template="empty",timeoutTicks=200)
 public static void storedCandidateReadDoesNotLoadChunk(GameTestHelper helper) throws Exception {
  var level=helper.getLevel();ChunkPos pos=new ChunkPos(2000000,2000000);
  helper.assertTrue(!level.getChunkSource().hasChunk(pos.x,pos.z),"probe chunk already loaded");
  var method=GeneratedMod.class.getDeclaredMethod("inspectStoredCandidate",net.minecraft.server.level.ServerLevel.class,ChunkPos.class);
  method.setAccessible(true);
  var future=(CompletableFuture<?>)method.invoke(null,level,pos);
  helper.succeedWhen(()->{
   helper.assertTrue(future.isDone(),"serialized chunk read still pending");
   helper.assertTrue(future.join()==StationWorldData.StationState.PENDING_GENERATION,"uncreated chunk was rejected");
   helper.assertTrue(!level.getChunkSource().hasChunk(pos.x,pos.z),"NBT inspection loaded a remote chunk");
  });
 }

 static CompoundTag fixture(){
  CompoundTag root=new CompoundTag();root.put("size",coords(33,3,19));root.putInt("DataVersion",3955);
  ListTag palettes=new ListTag();
  for(String decoration:List.of("minecraft:stone","minecraft:andesite")){
   ListTag palette=new ListTag();for(String id:List.of("create_aerofreight:freight_platform","create_aerofreight:dispatch_station","minecraft:chest","minecraft:air",decoration)){
    CompoundTag state=new CompoundTag();state.putString("Name",id);palette.add(state);
   }palettes.add(palette);
  }root.put("palettes",palettes);
  ListTag entries=new ListTag();
  for(int x=0;x<33;x++)for(int z=0;z<19;z++)entries.add(block(x,0,z,0));
  entries.add(block(16,1,8,1));entries.add(block(2,1,3,4));entries.add(block(16,1,4,3));
  for(int x:new int[]{15,16,31}){
   CompoundTag chest=block(x,1,2,2),data=new CompoundTag();data.putString("CustomName","\"freight fixture\"");
   ListTag items=new ListTag();CompoundTag item=new CompoundTag();item.putString("id","minecraft:diamond");item.putInt("count",3);item.putByte("Slot",(byte)0);items.add(item);data.put("Items",items);chest.put("nbt",data);entries.add(chest);
  }
  root.put("blocks",entries);return root;
 }
 static CompoundTag block(int x,int y,int z,int state){CompoundTag b=new CompoundTag();b.put("pos",coords(x,y,z));b.putInt("state",state);return b;}
 static ListTag coords(int x,int y,int z){ListTag p=new ListTag();p.add(IntTag.valueOf(x));p.add(IntTag.valueOf(y));p.add(IntTag.valueOf(z));return p;}
}
