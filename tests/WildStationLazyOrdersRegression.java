// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.StationTemplateEdges;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import java.nio.file.*;
import java.util.*;

public final class WildStationLazyOrdersRegression {
 public static void main(String[] args) throws Exception {
  net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
  net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
  var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
  testSavedPredictions(registries);
  BlockPos pos = new BlockPos(10,70,10);
  StationWorldData fresh = new StationWorldData();
  require(fresh.registerCompatGeneratedStation(null,pos), "registration must not require terrain/discovery or a live world");
  require(!fresh.ordersActivated(pos) && fresh.isOrderDestination(pos), "unvisited receiver must remain eligible");
  for(int i=0;i<10000;i++) fresh.tick(null);
  require(fresh.ordersAt(pos,0).isEmpty(), "unvisited station generated outgoing orders");
  CompoundTag saved=fresh.save(new CompoundTag(),registries);
  var loaded=StationWorldData.load(saved,registries);
  require(!loaded.ordersActivated(pos) && loaded.isConfirmedStation(pos), "dormant state lost on restart");
  var legacy=saved.copy();var record=legacy.getList("Stations",Tag.TAG_COMPOUND).getCompound(0);
  record.remove("OrderPoolActivated");record.remove("InitialOrdersComplete");record.remove("InitialOrderTarget");record.putLong("NextOrderAttemptTick",12345);
  var old=StationWorldData.load(legacy,registries);
  require(old.ordersActivated(pos) && !old.initialOrdersPending(pos), "legacy empty pools must stay active");
  require(old.save(new CompoundTag(),registries).getList("Stations",Tag.TAG_COMPOUND).getCompound(0).getLong("NextOrderAttemptTick")==12345,"legacy timer reset");
  fresh.rememberPlatformEdgeChecks(pos,List.of(pos.below(),pos.below().east()));
  var edgesReload=StationWorldData.load(fresh.save(new CompoundTag(),registries),registries);
  require(edgesReload.platformEdgeChecks(pos).equals(fresh.platformEdgeChecks(pos)),"boundary snapshot not durable");
  CompoundTag template=template();CompoundTag original=template.copy();
  var prepared=StationTemplateEdges.prepare(template);
  require(template.equals(original),"source NBT modified");
  check(prepared.root(),false);
  require(prepared.boundaryChecks().contains(new BlockPos(0,0,0)) && prepared.boundaryChecks().contains(new BlockPos(-1,0,0)),"external boundary missing");
  ListTag all=new ListTag();all.add(template.getList("palette",Tag.TAG_COMPOUND));ListTag stone=new ListTag();CompoundTag entry=new CompoundTag();entry.putString("Name","minecraft:stone");stone.add(entry);all.add(stone);template.remove("palette");template.put("palettes",all);
  var multi=StationTemplateEdges.prepare(template).root();check(multi,true);
  var blockTags=multi.getList("blocks",Tag.TAG_COMPOUND);var second=multi.getList("palettes",Tag.TAG_LIST).getList(1);
  for(int i=0;i<blockTags.size();i++) require(second.getCompound(blockTags.getCompound(i).getInt("state")).getString("Name").equals("minecraft:stone"),"alternate palette corrupted");
  Path file=Path.of(args[0],"src/main/resources/data/create_aerofreight/structure/freight_station/default.nbt");
  CompoundTag builtIn=NbtIo.readCompressed(file,NbtAccounter.create(32*1024*1024));
  var normalized=StationTemplateEdges.prepare(builtIn);require(!normalized.boundaryChecks().isEmpty(),"built-in boundaries absent");
  verifyAllEdges(normalized.root());
  System.out.println("Lazy wild station orders passed: dormant stations, legacy timers, prediction recovery, and NBT platform edges.");
  net.minecraft.Util.shutdownExecutors();
 }

 static void testSavedPredictions(RegistryAccess registries) {
     CompoundTag save = new CompoundTag();
     ListTag stations = new ListTag();
     save.put("Stations", stations);
     for (int x = 1; x <= 5; x++) {
         CompoundTag station = new CompoundTag();
         station.putInt("X", x);
         station.putInt("Y", 70);
         station.putBoolean("Predicted", true);
         station.putBoolean("DestinationValidationComplete", true);
         if (x == 2 || x == 3) {
             station.putString("ExternalBinding", x == 2 ? "minecraft:" : "");
             station.putString("ExternalStructure", x == 2 ? "minecraft:" : "");
         }
         if (x >= 4) station.putString("ExternalBinding", "example:station_set");
         if (x == 5) station.putString("ExternalStructure", "example:station");
         stations.add(station);
     }

     var loaded = StationWorldData.load(save, registries);
     for (int x = 1; x <= 3; x++) {
         BlockPos position = new BlockPos(x, 70, 0);
         require(loaded.isOrderDestination(position) && !loaded.isConfirmedStation(position),
                 "validated built-in prediction must recover from an absent or empty external ID");
     }
     require(loaded.isDirty(), "correcting the persisted placeholder must schedule a save");
     require(!loaded.isOrderDestination(new BlockPos(4, 70, 0)),
             "a damaged external record must be verified before becoming eligible again");
     require(!loaded.isOrderDestination(new BlockPos(5, 70, 0)),
             "a real external record must still require the current plan's validation");

     var repaired = loaded.save(new CompoundTag(), registries);
     var repairedStations = repaired.getList("Stations", Tag.TAG_COMPOUND);
     for (int i = 0; i < 4; i++) {
         var station = repairedStations.getCompound(i);
         require(!station.contains("ExternalBinding") && !station.contains("ExternalStructure"),
                 "invalid external IDs must be removed on save");
     }
     var external = repairedStations.getCompound(4);
     require(external.getString("ExternalBinding").equals("example:station_set")
                     && external.getString("ExternalStructure").equals("example:station"),
             "valid external metadata must round trip");
     var reloaded = StationWorldData.load(repaired, registries);
     require(reloaded.isOrderDestination(new BlockPos(2, 70, 0)) && !reloaded.isDirty(),
             "the repaired save must be eligible after another restart without rewriting it");
 }

 static void require(boolean v,String msg){if(!v)throw new AssertionError(msg);}
 static ListTag coords(int x,int y,int z){ListTag t=new ListTag();t.add(IntTag.valueOf(x));t.add(IntTag.valueOf(y));t.add(IntTag.valueOf(z));return t;}
 static CompoundTag template(){
  CompoundTag root=new CompoundTag();root.put("size",coords(2,1,1));ListTag p=new ListTag();CompoundTag s=new CompoundTag();s.putString("Name","create_aerofreight:freight_platform");p.add(s);root.put("palette",p);
  ListTag blocks=new ListTag();for(int x=0;x<2;x++){CompoundTag b=new CompoundTag();b.put("pos",coords(x,0,0));b.putInt("state",0);b.putString("test_marker","retained");blocks.add(b);}root.put("blocks",blocks);return root;
 }
 static void check(CompoundTag root,boolean multi){
  ListTag palette=multi?root.getList("palettes",Tag.TAG_LIST).getList(0):root.getList("palette",Tag.TAG_COMPOUND);
  ListTag blocks=root.getList("blocks",Tag.TAG_COMPOUND);
  for(int i=0;i<2;i++){var b=blocks.getCompound(i);var props=palette.getCompound(b.getInt("state")).getCompound("Properties");
   require(props.getString("east").equals(i==0?"false":"true") && props.getString("west").equals(i==0?"true":"false"),"shared palette entry not split by position");
   require(b.getString("test_marker").equals("retained"),"block data lost");}
 }
 static void verifyAllEdges(CompoundTag root){
  ListTag blocks=root.getList("blocks",Tag.TAG_COMPOUND),palette=root.getList("palette",Tag.TAG_COMPOUND);Set<BlockPos> platforms=new HashSet<>();
  for(int i=0;i<blocks.size();i++){var b=blocks.getCompound(i);var p=b.getList("pos",Tag.TAG_INT);if(palette.getCompound(b.getInt("state")).getString("Name").endsWith(":freight_platform"))platforms.add(new BlockPos(p.getInt(0),p.getInt(1),p.getInt(2)));}
  for(int i=0;i<blocks.size();i++){var b=blocks.getCompound(i);var p=b.getList("pos",Tag.TAG_INT);var pos=new BlockPos(p.getInt(0),p.getInt(1),p.getInt(2));if(!platforms.contains(pos))continue;var props=palette.getCompound(b.getInt("state")).getCompound("Properties");for(Direction d:Direction.Plane.HORIZONTAL)require(props.getString(d.getName()).equals(Boolean.toString(!platforms.contains(pos.relative(d)))),"built-in edge mismatch");}
 }
}
