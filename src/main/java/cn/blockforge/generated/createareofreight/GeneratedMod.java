// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.minecraft.ExternalStationStructures;

import cn.blockforge.generated.createareofreight.application.station.AnnularRegionTraversal;
import cn.blockforge.generated.createareofreight.application.station.SourceDiscoveryQueue;
import cn.blockforge.generated.createareofreight.application.station.StationSiteCache;
import cn.blockforge.generated.createareofreight.block.CargoStructureBlock;
import cn.blockforge.generated.createareofreight.block.CargoShellBlock;
import cn.blockforge.generated.createareofreight.block.ModifierCargoShellBlock;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.DispatchStationMenu;
import cn.blockforge.generated.createareofreight.block.FreightPlatformBlock;
import cn.blockforge.generated.createareofreight.block.FreightCageBlock;
import cn.blockforge.generated.createareofreight.block.FreightCageBlockEntity;
import cn.blockforge.generated.createareofreight.block.FreightCageBlockItem;
import cn.blockforge.generated.createareofreight.block.FreightCageCatcherBlock;
import cn.blockforge.generated.createareofreight.block.FreightCageCatcherBlockItem;
import cn.blockforge.generated.createareofreight.block.FreightDockingInterfaceBlock;
import cn.blockforge.generated.createareofreight.block.FreightDockingInterfaceBlockEntity;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationMenu;
import cn.blockforge.generated.createareofreight.block.PlayerPlatformMenu;
import cn.blockforge.generated.createareofreight.block.CargoGeneratorMenu;
import cn.blockforge.generated.createareofreight.block.PackingMachineBlock;
import cn.blockforge.generated.createareofreight.block.PackingMachineBlockEntity;
import cn.blockforge.generated.createareofreight.block.PackingMachineMenu;
import cn.blockforge.generated.createareofreight.block.OrderMachineBlock;
import cn.blockforge.generated.createareofreight.block.OrderMachineBlockEntity;
import cn.blockforge.generated.createareofreight.block.OrderMachineMenu;
import cn.blockforge.generated.createareofreight.block.PhysicsTractorBlock;
import cn.blockforge.generated.createareofreight.block.PhysicsTractorBlockEntity;
import cn.blockforge.generated.createareofreight.block.TractionAnchorBlock;
import cn.blockforge.generated.createareofreight.block.TractionAnchorBlockEntity;
import cn.blockforge.generated.createareofreight.item.FreightManifestMenu;
import cn.blockforge.generated.createareofreight.item.OrderRefreshDebugToolItem;
import cn.blockforge.generated.createareofreight.item.OrderTicketItem;
import cn.blockforge.generated.createareofreight.item.FriendshipCardItem;
import cn.blockforge.generated.createareofreight.item.FreightCompassItem;
import cn.blockforge.generated.createareofreight.item.FreightCompassTarget;
import cn.blockforge.generated.createareofreight.item.CustomOrderTicketItem;
import cn.blockforge.generated.createareofreight.item.CustomOrderTicketMenu;
import cn.blockforge.generated.createareofreight.item.ModifierOrderTicketItem;
import cn.blockforge.generated.createareofreight.item.ModifierOrderTicketMenu;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import cn.blockforge.generated.createareofreight.compat.simulated.FreightCompassNavigationTarget;
import cn.blockforge.generated.createareofreight.bootstrap.ModBootstrap;
import cn.blockforge.generated.createareofreight.bootstrap.CargoServices;
import cn.blockforge.generated.createareofreight.bootstrap.StationServices;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.WildStationTemplateService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import cn.blockforge.generated.createareofreight.block.FreightRadioBlock;
import cn.blockforge.generated.createareofreight.block.FreightRadioBlockEntity;
import cn.blockforge.generated.createareofreight.block.FreightRadioMenu;
import cn.blockforge.generated.createareofreight.block.NavigationChamberBlock;
import cn.blockforge.generated.createareofreight.block.NavigationChamberBlockEntity;
import cn.blockforge.generated.createareofreight.block.NavigationChamberMenu;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.inventory.MenuType;
import dev.simulated_team.simulated.content.blocks.nav_table.navigation_target.NavigationTarget;
import dev.simulated_team.simulated.index.SimRegistries;
import com.mojang.serialization.Codec;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.IntBinaryOperator;

@net.neoforged.fml.common.Mod(GeneratedMod.MOD_ID)
public final class GeneratedMod {
    public static final String MOD_ID = "create_aerofreight";

    /**
     * StructureSet 候选点的高度计算只与世界和候选区域有关，与订单来源站无关。
     * 订单刷新发生在主线程上，这个弱键缓存可避免多个站点在同一刷新周期重复执行地形高度查询。
     */
    private static final Map<ServerLevel, SeededStationDiscoveryCache> SEEDED_STATION_CACHES = new WeakHashMap<>();
    // World generation, registration validation and destination discovery share exact site results.
    private static final Map<net.minecraft.world.level.levelgen.RandomState, StationSiteCache<SiteKey, BlockPos>> SITE_CACHES = new WeakHashMap<>();
    private static final java.util.concurrent.atomic.AtomicLong SITE_CONFIGURATION_REVISION = new java.util.concurrent.atomic.AtomicLong();
    private record SiteKey(long seed, long chunk, int minHeight, int maxHeight, WildStationTemplateService.Layout layout) {}
    public record RegistrationPlan(boolean allowed, WildStationTemplateService.Layout layout, List<BlockPos> boundaryChecks) {}

    public static long stationConfigurationRevision() { return SITE_CONFIGURATION_REVISION.get(); }

    public static java.util.concurrent.CompletableFuture<RegistrationPlan> prepareStationRegistration(
            ServerLevel level, BlockPos anchor, boolean internal, String template) {
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            // An actual piece keeps its committed layout even if its placement policy was edited later.
            boolean allowed = !internal || isInternalStationCandidate(level, anchor, template != null);
            String selected = template == null ? knownStationTemplateFile(level, anchor) : template;
            return new RegistrationPlan(allowed, selected == null ? null : WildStationTemplateService.layout(selected),
                    selected == null ? List.of() : WildStationTemplateService.boundaryChecks(selected));
        }, STATION_REGISTRATION_EXECUTOR);
    }

    /** 单世界候选区域数量按全部已扫描邻域累计；容量放宽后重复刷新几乎全部命中缓存。 */
    private static final int MAX_SEEDED_STATION_CACHE_ENTRIES = 4096;
    /**
     * 候选点地形筛选是纯噪声计算但单次开销很大：一次完整邻域扫描若在服务器主线程同步完成，
     * 调试刷新会出现数秒卡顿。这里把未缓存区域交给后台线程解析，主线程每 tick 只做预算内的
     * 提交与登记；噪声查询不触碰区块数据，与原版并行世界生成线程的用法一致。
     */
    private static final Executor STATION_DISCOVERY_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "create_aerofreight-station-discovery");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    // Admission remains bounded by DefaultStationRegistrationService.MAX_PREPARATIONS.
    // Slow destination storage reads must not queue ahead of naturally generated station setup.
    private static final Executor STATION_REGISTRATION_EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "create_aerofreight-station-registration");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });
    private static final Map<ServerLevel, DestinationDiscovery> DESTINATION_DISCOVERIES = new WeakHashMap<>();
    private static final int DESTINATION_JOBS_PER_TICK = 2;
    private static final int DESTINATION_ENUMERATION_STEPS_PER_TICK = 64;
    private static final int DESTINATION_IN_FLIGHT_LIMIT = 4;
    private static final int DESTINATION_REGISTRATIONS_PER_TICK = 16;
    /** 每个来源站的距离环达到此目标后暂停发现，与订单目的地历史窗口独立。 */
    private static final int DESTINATION_TARGETS_PER_SOURCE = 16;
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENT_TYPES =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    public static final DeferredRegister<NavigationTarget> NAVIGATION_TARGETS =
            DeferredRegister.create(SimRegistries.Keys.NAVIGATION_TARGET, MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, MOD_ID);
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, MOD_ID);
    public static final DeferredHolder<StructureType<?>, StructureType<FreightStationStructure>> FREIGHT_STATION_STRUCTURE_TYPE =
            STRUCTURE_TYPES.register("freight_station", () -> () -> FreightStationStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<FreightStationDefaultStructure>> FREIGHT_STATION_DEFAULT_STRUCTURE_TYPE =
            STRUCTURE_TYPES.register("freight_station_default", () -> () -> FreightStationDefaultStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> FREIGHT_STATION_PIECE =
            STRUCTURE_PIECES.register("freight_station", () -> FreightStationPiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> FREIGHT_STATION_DEFAULT_PIECE =
            STRUCTURE_PIECES.register("freight_station_default", () -> FreightStationDefaultPiece::new);
    public static final DeferredHolder<Block, DispatchStationBlock> DISPATCH_STATION = BLOCKS.register(
            "dispatch_station",
            () -> new DispatchStationBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.item.DyeColor.GRAY)
                    // 野外配送站核心没有任何 mineable 工具标签，但要求正确工具才能掉落；
                    // 因而没有适配工具时仍可被缓慢挖掘，且不会误产生掉落。
                    .strength(1.5f, 3600000.0f)
                    .requiresCorrectToolForDrops()
                    .noLootTable()
                    .sound(SoundType.METAL)));

    public static final DeferredHolder<Block, CargoStructureBlock> CARGO_SHELL_SMALL = BLOCKS.register(
            "cargo_shell_small", () -> new CargoShellBlock(
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.BROWN)
                            .strength(1.5f, 3600000.0f)
                            .requiresCorrectToolForDrops()
                            .noLootTable()
                            .sound(SoundType.WOOD)));
    public static final DeferredHolder<Block, CargoStructureBlock> CARGO_SHELL_MEDIUM = BLOCKS.register(
            "cargo_shell_medium", () -> new CargoShellBlock(
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.BLUE)
                            .strength(1.5f, 3600000.0f)
                            .requiresCorrectToolForDrops()
                            .noLootTable()
                            .sound(SoundType.METAL)));
    public static final DeferredHolder<Block, CargoStructureBlock> CARGO_SHELL_LARGE = BLOCKS.register(
            "cargo_shell_large", () -> new CargoShellBlock(
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.RED)
                            .strength(1.5f, 3600000.0f)
                            .requiresCorrectToolForDrops()
                            .noLootTable()
                            .sound(SoundType.METAL)));
    public static final DeferredHolder<Block, CargoStructureBlock> CARGO_CONTAINER_SMALL = BLOCKS.register(
            "cargo_container_small", () -> new CargoStructureBlock(1, 1, 1, true,
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.BROWN)
                            .strength(-1.0f, 3600000.0f).sound(SoundType.WOOD)));
    public static final DeferredHolder<Block, CargoStructureBlock> CARGO_CONTAINER_MEDIUM = BLOCKS.register(
            "cargo_container_medium", () -> new CargoStructureBlock(2, 2, 3, true,
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.BLUE)
                            .strength(-1.0f, 3600000.0f).sound(SoundType.METAL)));
    public static final DeferredHolder<Block, CargoStructureBlock> CARGO_CONTAINER_LARGE = BLOCKS.register(
            "cargo_container_large", () -> new CargoStructureBlock(3, 3, 5, true,
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.RED)
                            .strength(-1.0f, 3600000.0f).sound(SoundType.METAL)));
    /** 旧版 3×3×11 黄色对接货柜核心，仅保留用于兼容已有存档和旧货物。 */
    public static final DeferredHolder<Block, CargoStructureBlock> CARGO_CONTAINER_YELLOW = BLOCKS.register(
            "cargo_container_yellow", () -> new CargoStructureBlock(3, 3, 11, true,
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.YELLOW)
                            .strength(-1.0f, 3600000.0f).sound(SoundType.METAL)));
    public static final DeferredHolder<Block, CargoStructureBlock> CARGO_SHELL_YELLOW = BLOCKS.register(
            "cargo_shell_yellow", () -> new CargoShellBlock(
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.YELLOW)
                            .strength(1.5f, 3600000.0f)
                            .requiresCorrectToolForDrops()
                            .noLootTable()
                            .sound(SoundType.METAL)));
    public static final DeferredHolder<Block, ModifierCargoShellBlock> MODIFIER_CARGO_SHELL = BLOCKS.register(
            "modifier_cargo_shell", () -> new ModifierCargoShellBlock(
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.PURPLE)
                            .strength(1.5f, 3600000.0f)
                            .requiresCorrectToolForDrops()
                            .noLootTable()
                            .sound(SoundType.METAL)));
    public static final DeferredHolder<Block, CargoStructureBlock> CARGO_FRAME = BLOCKS.register(
            "cargo_frame", () -> new CargoStructureBlock(1, 1, 1, false,
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.GRAY)
                            .strength(1.5f, 3600000.0f)
                            .requiresCorrectToolForDrops()
                            .noLootTable()
                            .sound(SoundType.METAL)));
    public static final DeferredHolder<Block, FreightPlatformBlock> FREIGHT_PLATFORM = BLOCKS.register(
            "freight_platform", () -> new FreightPlatformBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.item.DyeColor.YELLOW)
                    // 与原版石头相同的挖掘硬度；抗爆能力保持石头级别。
                    .strength(1.5f, 6.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)));

    public static final DeferredHolder<Block, PlayerDispatchStationBlock> PLAYER_DISPATCH_STATION = BLOCKS.register(
            "player_dispatch_station", () -> new PlayerDispatchStationBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.item.DyeColor.GREEN)
                    // 挖掘硬度为货运平台的两倍；与平台共用铁镐采集规则。
                    .strength(3.0f, 6.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)));
    public static final DeferredHolder<Block, FreightDockingInterfaceBlock> FREIGHT_DOCKING_INTERFACE = BLOCKS.register(
            "freight_docking_interface", () -> new FreightDockingInterfaceBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.item.DyeColor.GRAY)
                    .strength(3.5f)
                    .requiresCorrectToolForDrops()
                    .noLootTable()
                    .sound(SoundType.METAL)));
    public static final DeferredHolder<Block, PackingMachineBlock> PACKING_MACHINE = BLOCKS.register(
            "packing_machine", () -> new PackingMachineBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.item.DyeColor.ORANGE)
                    .strength(3.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)));
    public static final DeferredHolder<Block, OrderMachineBlock> ORDER_MACHINE = BLOCKS.register(
            "order_machine", () -> new OrderMachineBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.item.DyeColor.GRAY)
                    .strength(3.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)));
    public static final DeferredHolder<Block, FreightCageBlock> FREIGHT_CAGE =
            BLOCKS.register("freight_cage", () -> new FreightCageBlock(
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.BROWN)
                            .strength(2.5f, 6.0f).noOcclusion().requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FreightCageBlockEntity>> FREIGHT_CAGE_BE =
            BLOCK_ENTITY_TYPES.register("freight_cage", () -> BlockEntityType.Builder.of(
                    FreightCageBlockEntity::new, FREIGHT_CAGE.get()).build(null));
    public static final DeferredItem<FreightCageBlockItem> FREIGHT_CAGE_ITEM =
            ITEMS.register("freight_cage", () -> new FreightCageBlockItem(
                    FREIGHT_CAGE.get(), new Item.Properties()));
    public static final DeferredHolder<Block, FreightCageCatcherBlock> FREIGHT_CAGE_CATCHER =
            BLOCKS.register("freight_cage_catcher", () -> new FreightCageCatcherBlock(
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.GRAY)
                            .strength(2.5f, 6.0f).noOcclusion().requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredItem<FreightCageCatcherBlockItem> FREIGHT_CAGE_CATCHER_ITEM =
            ITEMS.register("freight_cage_catcher", () -> new FreightCageCatcherBlockItem(
                    FREIGHT_CAGE_CATCHER.get(), new Item.Properties()));
    public static final DeferredHolder<Block, PhysicsTractorBlock> PHYSICS_TRACTOR = BLOCKS.register(
            "physics_tractor", () -> new PhysicsTractorBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.item.DyeColor.BROWN).strength(3.5f, 6.0f).noOcclusion()
                    .requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredHolder<Block, TractionAnchorBlock> TRACTION_ANCHOR = BLOCKS.register(
            "traction_anchor", () -> new TractionAnchorBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.item.DyeColor.BROWN).strength(3.5f, 6.0f).noOcclusion()
                    .requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PhysicsTractorBlockEntity>> PHYSICS_TRACTOR_BE =
            BLOCK_ENTITY_TYPES.register("physics_tractor", () ->
                    BlockEntityType.Builder.of(PhysicsTractorBlockEntity::new, PHYSICS_TRACTOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TractionAnchorBlockEntity>> TRACTION_ANCHOR_BE =
            BLOCK_ENTITY_TYPES.register("traction_anchor", () ->
                    BlockEntityType.Builder.of(TractionAnchorBlockEntity::new, TRACTION_ANCHOR.get()).build(null));
    public static final DeferredHolder<Block, FreightRadioBlock> FREIGHT_TRANSMITTER =
            BLOCKS.register("freight_transmitter", GeneratedMod::newFreightRadio);
    public static final DeferredHolder<Block, FreightRadioBlock> FREIGHT_RECEIVER =
            BLOCKS.register("freight_receiver", GeneratedMod::newFreightRadio);
    public static final DeferredHolder<Block, NavigationChamberBlock> NAVIGATION_CHAMBER =
            BLOCKS.register("navigation_chamber", () -> new NavigationChamberBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.item.DyeColor.BROWN).strength(3.0f, 6.0f).noOcclusion()
                    .requiresCorrectToolForDrops().sound(SoundType.METAL)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NavigationChamberBlockEntity>> NAVIGATION_CHAMBER_BE =
            BLOCK_ENTITY_TYPES.register("navigation_chamber", () -> BlockEntityType.Builder.of(
                    NavigationChamberBlockEntity::new, NAVIGATION_CHAMBER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FreightRadioBlockEntity>> FREIGHT_RADIO_BE =
            BLOCK_ENTITY_TYPES.register("freight_radio", () ->
                    BlockEntityType.Builder.of(FreightRadioBlockEntity::new, FREIGHT_TRANSMITTER.get(), FREIGHT_RECEIVER.get()).build(null));

    private static FreightRadioBlock newFreightRadio() {
        return new FreightRadioBlock(BlockBehaviour.Properties.of()
                .mapColor(net.minecraft.world.item.DyeColor.BROWN).strength(3.0f, 6.0f).noOcclusion()
                .requiresCorrectToolForDrops().sound(SoundType.METAL));
    }
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FreightDockingInterfaceBlockEntity>> FREIGHT_DOCKING_INTERFACE_BE =
            BLOCK_ENTITY_TYPES.register("freight_docking_interface", () ->
                    BlockEntityType.Builder.of(FreightDockingInterfaceBlockEntity::new, FREIGHT_DOCKING_INTERFACE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PackingMachineBlockEntity>> PACKING_MACHINE_BE =
            BLOCK_ENTITY_TYPES.register("packing_machine", () ->
                    BlockEntityType.Builder.of(PackingMachineBlockEntity::new, PACKING_MACHINE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OrderMachineBlockEntity>> ORDER_MACHINE_BE =
            BLOCK_ENTITY_TYPES.register("order_machine", () ->
                    BlockEntityType.Builder.of(OrderMachineBlockEntity::new, ORDER_MACHINE.get()).build(null));

    public static final DeferredItem<BlockItem> DISPATCH_STATION_ITEM = blockItem("dispatch_station", DISPATCH_STATION);
    public static final DeferredItem<BlockItem> PLAYER_DISPATCH_STATION_ITEM = blockItem("player_dispatch_station", PLAYER_DISPATCH_STATION);
    public static final DeferredHolder<Block, cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock> ROUTE_DISPATCH_STATION =
            BLOCKS.register("dedicated_line_station", () -> new cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock(
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.GRAY)
                            .strength(1.5F, 3600000.0F).requiresCorrectToolForDrops().noLootTable()
                            .sound(SoundType.METAL).noOcclusion(), false));
    public static final DeferredItem<BlockItem> ROUTE_DISPATCH_STATION_ITEM = blockItem("dedicated_line_station", ROUTE_DISPATCH_STATION);
    public static final DeferredHolder<Block, cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock> PLAYER_DEDICATED_LINE_STATION =
            BLOCKS.register("player_dedicated_line_station", () -> new cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock(
                    BlockBehaviour.Properties.of().mapColor(net.minecraft.world.item.DyeColor.GREEN)
                            .strength(3.0F, 6.0F).requiresCorrectToolForDrops()
                            .sound(SoundType.METAL).noOcclusion(), true));
    public static final DeferredItem<BlockItem> PLAYER_DEDICATED_LINE_STATION_ITEM =
            blockItem("player_dedicated_line_station", PLAYER_DEDICATED_LINE_STATION);
    public static final DeferredItem<BlockItem> CARGO_CONTAINER_SMALL_ITEM = blockItem("cargo_container_small", CARGO_CONTAINER_SMALL);
    public static final DeferredItem<BlockItem> CARGO_CONTAINER_MEDIUM_ITEM = blockItem("cargo_container_medium", CARGO_CONTAINER_MEDIUM);
    public static final DeferredItem<BlockItem> CARGO_CONTAINER_LARGE_ITEM = blockItem("cargo_container_large", CARGO_CONTAINER_LARGE);
    public static final DeferredItem<BlockItem> CARGO_SHELL_SMALL_ITEM = blockItem("cargo_shell_small", CARGO_SHELL_SMALL);
    public static final DeferredItem<BlockItem> CARGO_SHELL_MEDIUM_ITEM = blockItem("cargo_shell_medium", CARGO_SHELL_MEDIUM);
    public static final DeferredItem<BlockItem> CARGO_SHELL_LARGE_ITEM = blockItem("cargo_shell_large", CARGO_SHELL_LARGE);
    public static final DeferredItem<BlockItem> CARGO_SHELL_YELLOW_ITEM = blockItem("cargo_shell_yellow", CARGO_SHELL_YELLOW);
    /** 词条外壳只供货物模板和管理员调试使用，不加入创造标签，也不提供配方。 */
    public static final DeferredItem<BlockItem> MODIFIER_CARGO_SHELL_ITEM = blockItem(
            "modifier_cargo_shell", MODIFIER_CARGO_SHELL);
    // 黄色货柜核心只作为订单/指令生成物，不放入创造标签，也不提供配方。
    public static final DeferredItem<BlockItem> CARGO_FRAME_ITEM = blockItem("cargo_frame", CARGO_FRAME);
    public static final DeferredItem<BlockItem> FREIGHT_PLATFORM_ITEM = blockItem("freight_platform", FREIGHT_PLATFORM);
    public static final DeferredItem<BlockItem> FREIGHT_DOCKING_INTERFACE_ITEM = blockItem("freight_docking_interface", FREIGHT_DOCKING_INTERFACE);
    public static final DeferredItem<BlockItem> PACKING_MACHINE_ITEM = blockItem("packing_machine", PACKING_MACHINE);
    public static final DeferredItem<BlockItem> ORDER_MACHINE_ITEM = blockItem("order_machine", ORDER_MACHINE);
    public static final DeferredItem<BlockItem> PHYSICS_TRACTOR_ITEM = blockItem("physics_tractor", PHYSICS_TRACTOR);
    public static final DeferredItem<BlockItem> TRACTION_ANCHOR_ITEM = blockItem("traction_anchor", TRACTION_ANCHOR);
    public static final DeferredItem<BlockItem> FREIGHT_TRANSMITTER_ITEM = blockItem("freight_transmitter", FREIGHT_TRANSMITTER);
    public static final DeferredItem<BlockItem> FREIGHT_RECEIVER_ITEM = blockItem("freight_receiver", FREIGHT_RECEIVER);
    public static final DeferredItem<BlockItem> NAVIGATION_CHAMBER_ITEM = blockItem("navigation_chamber", NAVIGATION_CHAMBER);
    public static final DeferredItem<Item> PACKED_CARGO = ITEMS.register(
            "packed_cargo", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> NORMAL_ORDER_TICKET = ITEMS.register(
            "normal_order_ticket", () -> new OrderTicketItem(false, new Item.Properties()));
    public static final DeferredItem<Item> SPECIAL_ORDER_TICKET = ITEMS.register(
            "special_order_ticket", () -> new OrderTicketItem(true, new Item.Properties()));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> CUSTOM_ORDER_TEMPLATE =
            DATA_COMPONENT_TYPES.register("custom_order_template", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.stringUtf8(128))
                    .build());
    public static final DeferredItem<Item> CUSTOM_ORDER_TICKET = ITEMS.register(
            "custom_order_ticket", () -> new CustomOrderTicketItem(new Item.Properties()));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> MODIFIER_ORDER_DATA =
            DATA_COMPONENT_TYPES.register("modifier_order_data", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.stringUtf8(ModifierOrderSnapshot.MAX_ENCODED_LENGTH))
                    .build());
    public static final DeferredItem<Item> MODIFIER_ORDER_TICKET = ITEMS.register(
            "modifier_order_ticket", () -> new ModifierOrderTicketItem(new Item.Properties()));
    public static final DeferredItem<Item> FREIGHT_MANIFEST = ITEMS.register(
            "freight_manifest", () -> new cn.blockforge.generated.createareofreight.item.FreightManifestItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FreightCompassTarget>> FREIGHT_COMPASS_TARGET =
            DATA_COMPONENT_TYPES.register("freight_compass_target", () -> DataComponentType.<FreightCompassTarget>builder()
                    .persistent(FreightCompassTarget.CODEC)
                    .networkSynchronized(FreightCompassTarget.STREAM_CODEC)
                    .build());
    public static final DeferredHolder<NavigationTarget, FreightCompassNavigationTarget> FREIGHT_COMPASS_NAVIGATION_TARGET =
            NAVIGATION_TARGETS.register("freight_compass", FreightCompassNavigationTarget::new);
    public static final DeferredItem<Item> FREIGHT_COMPASS = ITEMS.register(
            "freight_compass", () -> new FreightCompassItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> ORDER_REFRESH_DEBUG_TOOL = ITEMS.register(
            "order_refresh_debug_tool", () -> new OrderRefreshDebugToolItem(new Item.Properties().stacksTo(1)));
     public static final DeferredItem<Item> FRIENDSHIP_CARD = ITEMS.register(
             "friendship_card", () -> new FriendshipCardItem(new Item.Properties()));

    public static final DeferredHolder<MenuType<?>, MenuType<DispatchStationMenu>> DISPATCH_STATION_MENU = MENUS.register(
            "dispatch_station", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(DispatchStationMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<cn.blockforge.generated.createareofreight.block.RouteDispatchStationMenu>> ROUTE_DISPATCH_STATION_MENU =
            MENUS.register("route_dispatch_station", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                    cn.blockforge.generated.createareofreight.block.RouteDispatchStationMenu::client));
    public static final DeferredHolder<MenuType<?>, MenuType<FreightManifestMenu>> FREIGHT_MANIFEST_MENU = MENUS.register(
            "freight_manifest", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(FreightManifestMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<CustomOrderTicketMenu>> CUSTOM_ORDER_TICKET_MENU = MENUS.register(
            "custom_order_ticket", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                    CustomOrderTicketMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<ModifierOrderTicketMenu>> MODIFIER_ORDER_TICKET_MENU = MENUS.register(
            "modifier_order_ticket", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                    ModifierOrderTicketMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<cn.blockforge.generated.createareofreight.block.CargoListMenu>> CARGO_LIST_MENU = MENUS.register(
            "cargo_list", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                    cn.blockforge.generated.createareofreight.block.CargoListMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<PlayerDispatchStationMenu>> PLAYER_DISPATCH_STATION_MENU = MENUS.register(
            "player_dispatch_station", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(PlayerDispatchStationMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<PlayerPlatformMenu>> PLAYER_PLATFORM_MENU = MENUS.register(
            "player_platform", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(PlayerPlatformMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<CargoGeneratorMenu>> CARGO_GENERATOR_MENU = MENUS.register(
            "cargo_generator", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(CargoGeneratorMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<PackingMachineMenu>> PACKING_MACHINE_MENU = MENUS.register(
            "packing_machine", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(PackingMachineMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<FreightRadioMenu>> FREIGHT_RADIO_MENU = MENUS.register(
            "freight_radio", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(FreightRadioMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<NavigationChamberMenu>> NAVIGATION_CHAMBER_MENU = MENUS.register(
            "navigation_chamber", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(NavigationChamberMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<OrderMachineMenu>> ORDER_MACHINE_MENU = MENUS.register(
            "order_machine", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(OrderMachineMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<cn.blockforge.generated.createareofreight.admin.AdminOrderEditorMenu>> ADMIN_ORDER_EDITOR_MENU = MENUS.register(
            "admin_order_editor", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                    cn.blockforge.generated.createareofreight.admin.AdminOrderEditorMenu::new));

    public static Block cargoCore(int width) {
        return cargoCore(width, -1, -1);
    }

    /** 返回货物物理结构实际使用的中心方块；所有规格统一使用对应颜色的货柜外壳。 */
    public static Block cargoCore(int width, int height, int length) {
        return CargoServices.specifications().resolveOrLegacy(width, height, length).resolveCoreBlock();
    }

    public static Block cargoShell(int width) {
        return cargoShell(width, -1, -1);
    }

    public static Block cargoShell(int width, int height, int length) {
        return CargoServices.specifications().resolveOrLegacy(width, height, length).resolveShellBlock();
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATE_AEROFREIGHT_TAB = CREATIVE_TABS.register(
            "create_aerofreight", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.create_aerofreight.create_aerofreight"))
                    .icon(() -> new ItemStack(FREIGHT_MANIFEST.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(DISPATCH_STATION_ITEM.get());
                         output.accept(PLAYER_DISPATCH_STATION_ITEM.get());
                        output.accept(ROUTE_DISPATCH_STATION_ITEM.get());
                        output.accept(PLAYER_DEDICATED_LINE_STATION_ITEM.get());
                        // 三种旧货柜核心仅保留注册与识别，用于兼容旧存档和旧结构模板。
                        // 新货物统一由货柜外壳承担中心方块，创造模式调试请使用货柜生成器。
                         output.accept(CARGO_SHELL_SMALL_ITEM.get());
                         output.accept(CARGO_SHELL_MEDIUM_ITEM.get());
                         output.accept(CARGO_SHELL_LARGE_ITEM.get());
                         output.accept(CARGO_SHELL_YELLOW_ITEM.get());
                        output.accept(CARGO_FRAME_ITEM.get());
                        output.accept(FREIGHT_PLATFORM_ITEM.get());
                         output.accept(FREIGHT_DOCKING_INTERFACE_ITEM.get());
                         output.accept(PACKING_MACHINE_ITEM.get());
                         output.accept(ORDER_MACHINE_ITEM.get());
                         output.accept(PHYSICS_TRACTOR_ITEM.get());
                         output.accept(FREIGHT_CAGE_ITEM.get());
                         output.accept(FREIGHT_CAGE_CATCHER_ITEM.get());
                         output.accept(TRACTION_ANCHOR_ITEM.get());
                         output.accept(FREIGHT_TRANSMITTER_ITEM.get());
                         output.accept(FREIGHT_RECEIVER_ITEM.get());
                         output.accept(NAVIGATION_CHAMBER_ITEM.get());
                         output.accept(cn.blockforge.generated.createareofreight.registry.PrivateRedstone.TERMINAL_ITEM.get());
                         output.accept(cn.blockforge.generated.createareofreight.registry.PrivateRedstone.CONTROLLER.get());
                         output.accept(cn.blockforge.generated.createareofreight.registry.PrivateRedstone.TYPEWRITER_ITEM.get());
                         output.accept(cn.blockforge.generated.createareofreight.registry.PrivateRedstone.DIRECTIONAL_ITEM.get());
                         output.accept(cn.blockforge.generated.createareofreight.registry.PrivateRedstone.MODULATING_ITEM.get());
                         output.accept(PACKED_CARGO.get());
                         output.accept(NORMAL_ORDER_TICKET.get());
                         output.accept(SPECIAL_ORDER_TICKET.get());
                         output.accept(CUSTOM_ORDER_TICKET.get());
                         output.accept(MODIFIER_ORDER_TICKET.get());
                        output.accept(FREIGHT_MANIFEST.get());
                        output.accept(FREIGHT_COMPASS.get());
                         output.accept(ORDER_REFRESH_DEBUG_TOOL.get());
                         output.accept(FRIENDSHIP_CARD.get());
                    })
                    .build());

    // NeoForge 要求模组主类恰好只有一个 public 构造器；具体启动职责交给组合入口。
    public GeneratedMod(IEventBus modBus, net.neoforged.fml.ModContainer modContainer) {
        ModBootstrap.initialize(modBus, modContainer);
    }

    private static DeferredItem<BlockItem> blockItem(String id, DeferredHolder<Block, ? extends Block> block) {
        return ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    /** 只接受新的内部 StructureSet 计算出的锚点，拒绝数据包旧结构集产生的异常远端站点。 */
    public static boolean isInternalStationCandidate(ServerLevel level, BlockPos anchor) {
        return isInternalStationCandidate(level, anchor, false);
    }

    private static boolean isInternalStationCandidate(ServerLevel level, BlockPos anchor, boolean committedStart) {
        StructureSet set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET)
                .get(FREIGHT_STATION_SET_KEY);
        if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement placement)) return false;
        ChunkPos chunk = new ChunkPos(anchor);
        int centerRegionX = Math.floorDiv(chunk.x, placement.spacing());
        int centerRegionZ = Math.floorDiv(chunk.z, placement.spacing());
        int regionRadius = stationRegionSearchRadius(placement);
        for (int regionX = centerRegionX - regionRadius; regionX <= centerRegionX + regionRadius; regionX++) {
            for (int regionZ = centerRegionZ - regionRadius; regionZ <= centerRegionZ + regionRadius; regionZ++) {
                ChunkPos candidateChunk = potentialStationChunk(level, placement, regionX, regionZ);
                if (!isStationSearchCoordinate(level.getSeed(), candidateChunk, anchor)) continue;
                if (committedStart) return true;
                BlockPos expected = stationSite(level, candidateChunk, true);
                if (anchor.equals(expected)) return true;
            }
        }
        return false;
    }

    public static void ensureSeededDestinationStation(ServerLevel level, BlockPos source) {
        ensureSeededDestinationStations(level, source, 1);
    }

    /** 将理论目的地发现交给后台；旧区块资格验证完成前不会登记为订单候选。 */
    public static void ensureSeededDestinationStations(ServerLevel level, BlockPos source, int requiredCount) {
        if (requiredCount <= 0) return;
        queueDestinationDiscovery(level, source);
    }

    /**
     * 结构候选区块内的锚点范围。区块仍由 StructureSet 决定，但锚点不再固定在同一
     * 个局部坐标，从而避免站点在地图上呈现严格的方格线；范围始终留在候选区块附近，
     * 理论坐标查询和实际结构生成使用同一套种子算法。
     */
    public static final int STATION_LOCAL_X_MIN = 3;
    public static final int STATION_LOCAL_X_MAX = 13;
    public static final int STATION_LOCAL_Z_MIN = 2;
    public static final int STATION_LOCAL_Z_MAX = 13;
    /** 在 StructureSet 原始候选附近寻找岛面，最大偏移保持在相邻两格区块内。 */
    private static final int STATION_SITE_SEARCH_RADIUS = 24;
    private static final int STATION_SITE_SEARCH_STEP = 8;
    private static final int STATION_SITE_DISTANCE_PADDING = 48;
    private static final int[][] STATION_SITE_OFFSETS = createStationSiteOffsets();

    public static int stationAnchorX(long seed, ChunkPos chunk) {
        return chunk.getMinBlockX() + seededLocalOffset(seed, chunk.x, chunk.z, 0x51ED270B,
                STATION_LOCAL_X_MIN, STATION_LOCAL_X_MAX);
    }

    public static int stationAnchorZ(long seed, ChunkPos chunk) {
        return chunk.getMinBlockZ() + seededLocalOffset(seed, chunk.x, chunk.z, 0x7A4D3C19,
                STATION_LOCAL_Z_MIN, STATION_LOCAL_Z_MAX);
    }

    private static int seededLocalOffset(long seed, int chunkX, int chunkZ, int salt, int minimum, int maximum) {
        long value = seed ^ ((long) chunkX * 341873128712L) ^ ((long) chunkZ * 132897987541L) ^ salt;
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        value ^= value >>> 31;
        return minimum + (int) Math.floorMod(value, maximum - minimum + 1);
    }

    private static int[][] createStationSiteOffsets() {
        List<int[]> offsets = new ArrayList<>();
        offsets.add(new int[]{0, 0});
        for (int radius = STATION_SITE_SEARCH_STEP; radius <= STATION_SITE_SEARCH_RADIUS;
             radius += STATION_SITE_SEARCH_STEP) {
            for (int x = -radius; x <= radius; x += STATION_SITE_SEARCH_STEP) {
                offsets.add(new int[]{x, -radius});
                offsets.add(new int[]{x, radius});
            }
            for (int z = -radius + STATION_SITE_SEARCH_STEP; z < radius; z += STATION_SITE_SEARCH_STEP) {
                offsets.add(new int[]{-radius, z});
                offsets.add(new int[]{radius, z});
            }
        }
        return offsets.toArray(int[][]::new);
    }

    /**
     * 对固定的方形搜索序列做种子确定的旋转和镜像。真实结构与理论目的地都经过此方法，
     * 因此不加载区块也能得到完全相同的最终坐标。
     */
    private static long transformStationOffset(long seed, ChunkPos chunk, int[] offset) {
        long mixed = seed ^ ((long) chunk.x * 341873128712L) ^ ((long) chunk.z * 132897987541L)
                ^ 0x6A09E667F3BCC909L;
        int transform = (int) Math.floorMod(mixed ^ (mixed >>> 32), 8);
        int x = offset[0];
        int z = offset[1];
        if ((transform & 4) != 0) x = -x;
        return switch (transform & 3) {
            case 1 -> packOffset(-z, x);
            case 2 -> packOffset(-x, -z);
            case 3 -> packOffset(z, -x);
            default -> packOffset(x, z);
        };
    }

    private static long packOffset(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    private static int stationRegionSearchRadius(RandomSpreadStructurePlacement placement) {
        int movedChunks = (STATION_SITE_SEARCH_RADIUS + 15) / 16;
        return Math.max(1, (movedChunks + placement.spacing() - 1) / placement.spacing());
    }

    private static boolean isStationSearchCoordinate(long seed, ChunkPos candidateChunk, BlockPos anchor) {
        int baseX = stationAnchorX(seed, candidateChunk);
        int baseZ = stationAnchorZ(seed, candidateChunk);
        for (int[] rawOffset : STATION_SITE_OFFSETS) {
            long offset = transformStationOffset(seed, candidateChunk, rawOffset);
            if (baseX + (int) (offset >> 32) == anchor.getX()
                    && baseZ + (int) offset == anchor.getZ()) return true;
        }
        return false;
    }
    /** 使用不与旧数据包同名的内部结构集，避免其 spacing/separation 覆盖野外站点网格。 */
    private static final ResourceLocation FREIGHT_STATION_SET_ID =
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "freight_station_network");
    private static final ResourceKey<StructureSet> FREIGHT_STATION_SET_KEY =
            ResourceKey.create(Registries.STRUCTURE_SET, FREIGHT_STATION_SET_ID);
    /** 旧版/数据包兼容结构集可能继续使用这些资源名。 */
    private static final ResourceKey<StructureSet> LEGACY_FREIGHT_STATION_SET_KEY =
            ResourceKey.create(Registries.STRUCTURE_SET,
                    ResourceLocation.fromNamespaceAndPath(MOD_ID, "freight_station"));
    private static final ResourceKey<StructureSet> LEGACY_FREIGHT_STATIONS_SET_KEY =
            ResourceKey.create(Registries.STRUCTURE_SET,
                    ResourceLocation.fromNamespaceAndPath(MOD_ID, "freight_stations"));

    /** 普通订单目的地候选站点的搜索范围：128 区块，覆盖完整的野外站点间距上限。 */
    static final int MAX_STATION_FIND_RADIUS_CHUNKS = 128;

    /** Keeps a seeded traversal of each structure set's distance ring without storing its regions. */
    private static SourceDiscoveryQueue.Cursor<DestinationJob> ringJobs(ServerLevel level, DestinationRange range) {
        int minimum = Math.max(0, range.minimumDistance() - STATION_SITE_DISTANCE_PADDING);
        int maximum = range.maximumDistance() + STATION_SITE_DISTANCE_PADDING;
        long minimumSquared = (long) minimum * minimum;
        long maximumSquared = (long) maximum * maximum;
        long seed = level.getSeed();
        BlockPos origin = range.source();
        var cursors = new ArrayDeque<PlacementCursor>();
        for (StationPlacement entry : canDiscoverInternalStations(level) ? stationPlacements(level) : List.<StationPlacement>of()) {
            var cursor = new AnnularRegionTraversal.Cursor(origin.getX(), origin.getZ(), entry.placement().spacing(),
                    STATION_LOCAL_X_MIN, STATION_LOCAL_X_MAX, STATION_LOCAL_Z_MIN, STATION_LOCAL_Z_MAX, minimum, maximum,
                    seed ^ origin.asLong() ^ ((long) minimum << 32) ^ maximum
                            ^ (0x9E3779B97F4A7C15L * cursors.size()));
            if (cursor.hasNext()) cursors.addLast(new PlacementCursor(entry, cursor));
        }
        var internal = new SourceDiscoveryQueue.Cursor<DestinationJob>() {
            @Override public boolean hasNext() { return !cursors.isEmpty(); }

            @Override public DestinationJob advance() {
                var entry = cursors.removeFirst();
                var region = entry.cursor().advance();
                if (entry.cursor().hasNext()) cursors.addLast(entry);
                if (region == null) return null;
                RandomSpreadStructurePlacement placement = entry.placement().placement();
                ChunkPos chunk = potentialStationChunk(level, placement, region.x(), region.z());
                long dx = (long) stationAnchorX(seed, chunk) - origin.getX();
                long dz = (long) stationAnchorZ(seed, chunk) - origin.getZ();
                long distanceSquared = dx * dx + dz * dz;
                if (distanceSquared <= minimumSquared || distanceSquared >= maximumSquared) return null;
                return new DestinationJob(placement, region.x(), region.z(), entry.placement().strictTerrain(),
                        origin, range.minimumDistance(), range.maximumDistance());
            }
        };
        var external = new ArrayDeque<>(ExternalStationStructures.world(level).cursors(level, origin,
                range.minimumDistance(), range.maximumDistance(), STATION_DISCOVERY_EXECUTOR));
        if (external.isEmpty()) return internal;
        return new SourceDiscoveryQueue.Cursor<>() {
            private boolean internalTurn;
            @Override public boolean hasNext() { return internal.hasNext() || !external.isEmpty(); }
            @Override public DestinationJob advance() {
                internalTurn = !internalTurn;
                if (internal.hasNext() && (internalTurn || external.isEmpty())) return internal.advance();
                if (external.isEmpty()) return null;
                var cursor = external.removeFirst();
                var candidate = cursor.advance();
                if (cursor.hasNext()) external.addLast(cursor);
                return candidate == null ? null : new DestinationJob(null, 0, 0, false, origin,
                        range.minimumDistance(), range.maximumDistance(), candidate);
            }
        };
    }

    private record PlacementCursor(StationPlacement placement, AnnularRegionTraversal.Cursor cursor) {}

    private static boolean canDiscoverInternalStations(ServerLevel level) {
        return FreightGameplayConfig.generateWildDispatchStations()
                && WildStationStructureConfig.entries().stream()
                        .anyMatch(entry -> entry.allowsDimension(level.dimension().location(), true));
    }

    /**
     * 把来源站周围的候选区域排入后台发现队列。地形和区块存档状态均在后台读取，
     * 主线程不会加载目的地区块，也不会在验证完成前登记理论目的地。
     */
    public static void queueDestinationDiscovery(ServerLevel level, BlockPos source) {
        queueDestinationDiscovery(level, source,
                OrderDestinationDistanceConfig.normalMinDistance(),
                OrderDestinationDistanceConfig.normalMaxDistance());
    }

    /** 为词条长途订单登记独立距离环；继续沿用后台噪声解析和旧区块三状态校验。 */
    public static void queueDestinationDiscovery(ServerLevel level, BlockPos source,
                                                 int minimumDistance, int maximumDistance) {
        if (!canDiscoverInternalStations(level) && ExternalStationStructures.world(level).isEmpty()) return;
        int minimum = Math.max(0, minimumDistance);
        int maximum = Math.max(minimum + 1, maximumDistance);
        StationWorldData data = StationWorldData.get(level);
        if (data.isDiscoverySourceRemoved(source)) return;
        DestinationDiscovery discovery = destinationDiscovery(level);
        DestinationRange request = new DestinationRange(source.immutable(), minimum, maximum);
        discovery.requests.request(request, request.source(), level.getGameTime(),
                () -> !data.hasEnoughDestinationCandidates(source, minimum, maximum, DESTINATION_TARGETS_PER_SOURCE),
                () -> ringJobs(level, request));
    }

    public static void invalidateDestinationDiscoveryRanges(ServerLevel level, Set<OrderDestinationDistanceConfig.SearchRange> ranges) {
        synchronized (DESTINATION_DISCOVERIES) {
            DestinationDiscovery discovery = DESTINATION_DISCOVERIES.get(level);
            if (discovery != null) discovery.requests.invalidate(key -> ranges.contains(
                    new OrderDestinationDistanceConfig.SearchRange(key.minimumDistance(), key.maximumDistance())));
        }
        PlayerStationData.get(level).invalidateModifierRouteDiscovery(ranges);
    }

    /** 站点注销时只释放来源查询；有效共享目的地和已接订单不受影响。 */
    public static void cancelDestinationDiscovery(ServerLevel level, BlockPos source) {
        synchronized (DESTINATION_DISCOVERIES) {
            DestinationDiscovery discovery = DESTINATION_DISCOVERIES.get(level);
            if (discovery != null) discovery.requests.cancelSource(source);
        }
    }

    public static void clearDestinationDiscoveries(ServerLevel level) {
        synchronized (SITE_CACHES) { SITE_CACHES.remove(level.getChunkSource().randomState()); }
        synchronized (SEEDED_STATION_CACHES) { SEEDED_STATION_CACHES.remove(level); }
        synchronized (DESTINATION_DISCOVERIES) {
            DestinationDiscovery discovery = DESTINATION_DISCOVERIES.remove(level);
            if (discovery != null) discovery.close();
        }
    }

    /** 每个服务器 tick 消费一批后台解析结果并提交新的候选任务；两个环节都有严格预算。 */
    public static void pumpDestinationDiscovery(ServerLevel level) {
        pumpDestinationDiscovery(level, false);
    }

    /** inlineResolution=true 只供测试夹具同步等待结果；正式 tick 始终使用非阻塞分支。 */
    public static void pumpDestinationDiscovery(ServerLevel level, boolean inlineResolution) {
        DestinationDiscovery discovery;
        synchronized (DESTINATION_DISCOVERIES) {
            discovery = DESTINATION_DISCOVERIES.get(level);
        }
        if (discovery == null) return;
        discovery.useSearchPlan(ExternalStationStructures.world(level), canDiscoverInternalStations(level));
        StationWorldData data = StationWorldData.get(level);
        long now = level.getGameTime();
        int completed = 0;
        ResolvedPredictedValidation migrated;
        while (completed < DESTINATION_REGISTRATIONS_PER_TICK
                && (migrated = discovery.validationResults.poll()) != null) {
            discovery.inFlight = Math.max(0, discovery.inFlight - 1);
            if (migrated.external() == null) {
                data.completePredictedValidation(level, migrated.anchor(), migrated.candidateChunk(),
                        migrated.configurationRevision() == stationConfigurationRevision() ? migrated.state() : null);
            } else {
                data.completeExternalRevalidation(level, migrated.external(), migrated.state());
            }
            completed++;
        }
        ResolvedDestination done;
        while (completed < DESTINATION_REGISTRATIONS_PER_TICK && (done = discovery.results.poll()) != null) {
            discovery.inFlight = Math.max(0, discovery.inFlight - 1);
            completed++;
            applyDiscoveryResult(level, data, discovery, done, now);
        }
        for (int step = 0; step < DESTINATION_ENUMERATION_STEPS_PER_TICK; step++) {
            if (!discovery.requests.enumerate(now)) break;
        }
        int submitted = 0;
        Map<DestinationRange, Boolean> fullRanges = new HashMap<>();
        while (submitted < DESTINATION_JOBS_PER_TICK && discovery.inFlight < DESTINATION_IN_FLIGHT_LIMIT) {
            PredictedValidationJob validation = discovery.pollValidation();
            if (validation != null) {
                if (inlineResolution) {
                    discovery.validationResults.add(resolvePredictedValidation(level, validation).join());
                } else {
                    discovery.inFlight++;
                    discovery.deliver(resolvePredictedValidation(level, validation), discovery.validationResults);
                }
                submitted++;
                continue;
            }
            var task = discovery.requests.poll(now);
            if (task == null) break;
            submitted++;
            DestinationJob job = task.job();
            DestinationRange range = task.key();
            if (fullRanges.computeIfAbsent(range, ignored -> data.hasEnoughDestinationCandidates(
                    job.source(), job.minimumDistance(), job.maximumDistance(), DESTINATION_TARGETS_PER_SOURCE))) {
                discovery.requests.pause(task, now);
                continue;
            }
            if (inlineResolution) {
                ResolvedDestination resolved = resolveDestination(level, task).join();
                applyDiscoveryResult(level, data, discovery, resolved, now);
                fullRanges.remove(range);
            } else {
                discovery.inFlight++;
                discovery.deliver(resolveDestination(level, task), discovery.results);
            }
        }
    }

    private static void applyDiscoveryResult(ServerLevel level, StationWorldData data, DestinationDiscovery discovery,
                                             ResolvedDestination resolved, long now) {
        var task = resolved.task();
        if (!discovery.requests.isCurrent(task)) return;
        if (!resolved.retry() && registerDiscoveryResult(level, data, task.job(), resolved)) {
            data.refillAfterDestinationDiscovery(level, task.job().source());
        }
        discovery.requests.complete(task, now, resolved.retry());
    }

    private static CompletableFuture<ResolvedDestination> resolveDestination(ServerLevel level,
            SourceDiscoveryQueue.Work<DestinationRange, DestinationJob> task) {
        DestinationJob job = task.job();
        if (job.external() != null) return resolveExternalDestination(level, task, job.external());
        ChunkPos candidateChunk = potentialStationChunk(level, job.placement(), job.regionX(), job.regionZ());
        return CompletableFuture.supplyAsync(() -> seededStationCandidate(level, job.placement(), job.regionX(),
                job.regionZ(), job.strictTerrain()), STATION_DISCOVERY_EXECUTOR)
                .thenCompose(candidate -> candidate == null
                        ? CompletableFuture.completedFuture(new ResolvedDestination(task, null, candidateChunk, null))
                        : inspectStoredCandidate(level, candidateChunk)
                            .thenApply(state -> new ResolvedDestination(task, candidate, candidateChunk, state)))
                .exceptionally(failure -> new ResolvedDestination(task, null, candidateChunk, null, null, true));
    }

    private static CompletableFuture<ResolvedDestination> resolveExternalDestination(ServerLevel level,
            SourceDiscoveryQueue.Work<DestinationRange, DestinationJob> task, ExternalStationStructures.Candidate candidate) {
        ChunkPos chunk = candidate.chunk();
        return CompletableFuture.supplyAsync(() -> candidate.resolve(level), STATION_DISCOVERY_EXECUTOR)
                .thenCompose(prediction -> prediction == null
                        ? CompletableFuture.completedFuture(new ResolvedDestination(task, null, chunk, null))
                        : ExternalStationStructures.inspectStored(level, chunk, prediction).thenApply(state ->
                                new ResolvedDestination(task, prediction.core(), chunk, state, prediction, false)))
                .exceptionally(failure -> new ResolvedDestination(task, null, chunk, null, null, true));
    }

    private static boolean registerDiscoveryResult(ServerLevel level, StationWorldData data, DestinationJob job,
                                                   ResolvedDestination resolved) {
        if (job.external() == null) return canDiscoverInternalStations(level)
                && registerDiscoveredStation(level, data, job, resolved.candidate(), resolved.candidateChunk(), resolved.state());
        var prediction = resolved.external();
        if (prediction == null || resolved.state() == null || job.external().plan() != ExternalStationStructures.world(level)
                || !cn.blockforge.generated.createareofreight.application.order.OrderDestinationGeometry.within(job.source(),
                        prediction.core(), job.minimumDistance(), job.maximumDistance(), false)) return false;
        BlockPos core = prediction.core();
        var loaded = level.getChunkSource().getChunkNow(core.getX() >> 4, core.getZ() >> 4);
        if (loaded != null) {
            if (loaded.getBlockState(core).is(DISPATCH_STATION.get())) data.registerStation(level, core);
            else data.rejectExternalPrediction(level, prediction);
        } else if (resolved.state() == StationWorldData.StationState.INVALID_EXISTING_CHUNK) {
            data.rejectExternalPrediction(level, prediction);
        } else if (resolved.state() == StationWorldData.StationState.CONFIRMED) {
            data.registerStation(level, core);
        } else {
            data.registerExternalPrediction(level, prediction, resolved.candidateChunk(), job.external().plan());
        }
        return data.isOrderDestination(core);
    }

    private static CompletableFuture<ResolvedPredictedValidation> resolvePredictedValidation(ServerLevel level,
                                                                           PredictedValidationJob job) {
        if (job.external() != null) {
            var check = job.external();
            return ExternalStationStructures.revalidate(level, check, STATION_DISCOVERY_EXECUTOR)
                    .handle((state, failure) -> new ResolvedPredictedValidation(job.anchor(), check.start(), state, check));
        }
        long revision = stationConfigurationRevision();
        return CompletableFuture.supplyAsync(() -> {
            for (ChunkPos candidateChunk : job.candidateChunks()) {
                BlockPos expected = stationSite(level, candidateChunk, true);
                if (!job.anchor().equals(expected) && !level.dimension().equals(Level.OVERWORLD)) continue;
                if (!job.anchor().equals(expected)) expected = stationSite(level, candidateChunk, false);
                if (!job.anchor().equals(expected)) continue;
                return candidateChunk;
            }
            return (ChunkPos) null;
        }, STATION_DISCOVERY_EXECUTOR).thenCompose(candidateChunk -> candidateChunk == null
                ? findCommittedStationStart(level, job.anchor(), job.candidateChunks(), 0).thenApply(committed ->
                        new ResolvedPredictedValidation(job.anchor(), committed == null ? new ChunkPos(job.anchor()) : committed,
                                committed == null ? StationWorldData.StationState.EXCLUDED_BY_CONFIGURATION
                                        : StationWorldData.StationState.PENDING_GENERATION, null, revision))
                : inspectStoredCandidate(level, candidateChunk).thenApply(state ->
                        new ResolvedPredictedValidation(job.anchor(), candidateChunk, state, null, revision)))
                .exceptionally(failure -> new ResolvedPredictedValidation(job.anchor(), new ChunkPos(job.anchor()), null, null, revision));
    }

    private static CompletableFuture<ChunkPos> findCommittedStationStart(ServerLevel level, BlockPos anchor,
                                                                         List<ChunkPos> candidates, int index) {
        if (index >= candidates.size()) return CompletableFuture.completedFuture(null);
        ChunkPos candidate = candidates.get(index);
        return level.getChunkSource().chunkMap.read(candidate).thenCompose(stored -> {
            if (stored.isPresent()) {
                var starts = stored.get().getCompound("structures").getCompound("starts");
                for (String key : starts.getAllKeys()) {
                    if (!isFreightStationStructureId(key)) continue;
                    var pieces = starts.getCompound(key).getList("Children", net.minecraft.nbt.Tag.TAG_COMPOUND);
                    for (int i = 0; i < pieces.size(); i++) {
                        var piece = pieces.getCompound(i);
                        if (piece.contains("AnchorX", net.minecraft.nbt.Tag.TAG_INT) && anchor.getX() == piece.getInt("AnchorX")
                                && anchor.getY() == piece.getInt("AnchorY") && anchor.getZ() == piece.getInt("AnchorZ"))
                            return CompletableFuture.completedFuture(candidate);
                    }
                }
            }
            return findCommittedStationStart(level, anchor, candidates, index + 1);
        });
    }

    /**
     * 理论站点的统一登记入口：距离与去重规则与订单网络原语义一致。
     * StructureSet 的确定性候选本身就是合法目的地；不能用已登记站点的
     * 500 格邻近防重规则过滤它，否则出生点附近和边界区域会只剩少数候选。
     * 返回值表示该候选现在是否拥有站点记录，与原 ensureSeeded 计数规则一致。
     */
    private static boolean registerDiscoveredStation(ServerLevel level, StationWorldData data,
                                                     DestinationJob job, BlockPos candidate, ChunkPos candidateChunk,
                                                     StationWorldData.StationState state) {
        if (candidate == null || state == null) return false;
        long dx = (long) candidate.getX() - job.source().getX();
        long dz = (long) candidate.getZ() - job.source().getZ();
        long distanceSqr = dx * dx + dz * dz;
        long minimum = (long) job.minimumDistance() * job.minimumDistance();
        long maximum = (long) job.maximumDistance() * job.maximumDistance();
        if (distanceSqr <= minimum || distanceSqr >= maximum) return false;
        if (state == StationWorldData.StationState.INVALID_EXISTING_CHUNK) {
            data.rejectGeneratedStation(level, candidate);
            return false;
        }
        if (data.hasStation(candidate)) {
            data.completePredictedValidation(level, candidate, candidateChunk, state);
            return data.isOrderDestination(candidate);
        }
        data.registerPredictedStation(level, candidate, candidateChunk);
        return data.isOrderDestination(candidate);
    }

    private static DestinationDiscovery destinationDiscovery(ServerLevel level) {
        var plan = ExternalStationStructures.world(level);
        synchronized (DESTINATION_DISCOVERIES) {
            var discovery = DESTINATION_DISCOVERIES.computeIfAbsent(level, ignored -> new DestinationDiscovery());
            discovery.useSearchPlan(plan, canDiscoverInternalStations(level));
            return discovery;
        }
    }

    /**
     * 旧版存档只保存了 predicted 坐标。迁移时先反推出可能的 StructureSet 起始区块，
     * 再由后台读取区块 NBT；全过程不会申请区块票或触发世界生成。
     */
    public static boolean queuePredictedDestinationValidation(ServerLevel level, BlockPos anchor) {
        return destinationDiscovery(level).enqueueValidation(new PredictedValidationJob(
                anchor.immutable(), candidateChunksForAnchor(level, anchor), null));
    }

    static void queueExternalDestinationRevalidation(ServerLevel level, ExternalStationStructures.Revalidation check) {
        destinationDiscovery(level).validationQueue.addLast(new PredictedValidationJob(
                check.prediction().core(), List.of(), check));
    }

    private static List<ChunkPos> candidateChunksForAnchor(ServerLevel level, BlockPos anchor) {
        ChunkPos anchorChunk = new ChunkPos(anchor);
        Map<Long, ChunkPos> candidates = new LinkedHashMap<>();
        for (StationPlacement stationPlacement : stationPlacements(level)) {
            RandomSpreadStructurePlacement placement = stationPlacement.placement();
            int centerRegionX = Math.floorDiv(anchorChunk.x, placement.spacing());
            int centerRegionZ = Math.floorDiv(anchorChunk.z, placement.spacing());
            int regionRadius = stationRegionSearchRadius(placement);
            for (int regionX = centerRegionX - regionRadius; regionX <= centerRegionX + regionRadius; regionX++) {
                for (int regionZ = centerRegionZ - regionRadius; regionZ <= centerRegionZ + regionRadius; regionZ++) {
                    ChunkPos candidate = potentialStationChunk(level, placement, regionX, regionZ);
                    if (isStationSearchCoordinate(level.getSeed(), candidate, anchor)) {
                        candidates.putIfAbsent(candidate.toLong(), candidate);
                    }
                }
            }
        }
        return List.copyOf(candidates.values());
    }

    private static CompletableFuture<StationWorldData.StationState> inspectStoredCandidate(ServerLevel level, ChunkPos candidateChunk) {
        // Only inspect serialized NBT. Completing I/O enqueues a result, never mutates world data.
        return level.getChunkSource().chunkMap.read(candidateChunk).thenApply(stored -> {
            if (stored.isEmpty()) return StationWorldData.StationState.PENDING_GENERATION;
            CompoundTag chunk = stored.get();
            String rawStatus = chunk.getString("Status");
            ChunkStatus status = rawStatus.isBlank() ? null : ChunkStatus.byName(rawStatus);
            if (status == null || !status.isOrAfter(ChunkStatus.STRUCTURE_STARTS)) {
                return StationWorldData.StationState.PENDING_GENERATION;
            }
            CompoundTag starts = chunk.getCompound("structures").getCompound("starts");
            for (String key : starts.getAllKeys()) {
                CompoundTag start = starts.getCompound(key);
                if (isFreightStationStructureId(key)
                        && !StructureStart.INVALID_START_ID.equals(start.getString("id"))) {
                    return StationWorldData.StationState.PENDING_GENERATION;
                }
            }
            return StationWorldData.StationState.INVALID_EXISTING_CHUNK;
        });
    }

    private static boolean isFreightStationStructureId(String rawId) {
        ResourceLocation id = ResourceLocation.tryParse(cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonicalId(rawId));
        return id != null && MOD_ID.equals(id.getNamespace())
                && id.getPath().contains("freight_station");
    }

    /** 一个待解析的候选区域任务；source 记录触发发现的来源站，用于登记时的距离过滤。 */
    private record DestinationRange(BlockPos source, int minimumDistance, int maximumDistance) {}

    private record DestinationJob(RandomSpreadStructurePlacement placement, int regionX, int regionZ,
                                  boolean strictTerrain, BlockPos source,
                                  int minimumDistance, int maximumDistance, ExternalStationStructures.Candidate external) {
        DestinationJob(RandomSpreadStructurePlacement placement, int regionX, int regionZ, boolean strictTerrain,
                       BlockPos source, int minimumDistance, int maximumDistance) {
            this(placement, regionX, regionZ, strictTerrain, source, minimumDistance, maximumDistance, null);
        }
    }

    private record ResolvedDestination(SourceDiscoveryQueue.Work<DestinationRange, DestinationJob> task,
                                       BlockPos candidate, ChunkPos candidateChunk,
                                       StationWorldData.StationState state, ExternalStationStructures.Prediction external,
                                               boolean retry) {
        ResolvedDestination(SourceDiscoveryQueue.Work<DestinationRange, DestinationJob> task, BlockPos candidate,
                            ChunkPos candidateChunk, StationWorldData.StationState state) {
            this(task, candidate, candidateChunk, state, null, false);
        }
    }

    private record PredictedValidationJob(BlockPos anchor, List<ChunkPos> candidateChunks,
                                          ExternalStationStructures.Revalidation external) {}

    private record ResolvedPredictedValidation(BlockPos anchor, ChunkPos candidateChunk,
                                               StationWorldData.StationState state,
                                               ExternalStationStructures.Revalidation external, long configurationRevision) {
        ResolvedPredictedValidation(BlockPos anchor, ChunkPos candidateChunk, StationWorldData.StationState state,
                                    ExternalStationStructures.Revalidation external) {
            this(anchor, candidateChunk, state, external, Long.MIN_VALUE);
        }
    }

    /** 后台发现队列；队列与登记只在主线程访问，results 由后台线程回填。 */
    private static final class DestinationDiscovery {
        private ExternalStationStructures.WorldPlan externalPlan;
        private boolean includeInternal;
        private long configurationRevision = Long.MIN_VALUE;
        private final SourceDiscoveryQueue<DestinationRange, BlockPos, DestinationJob> requests =
                new SourceDiscoveryQueue<>();
        private final ConcurrentLinkedQueue<ResolvedDestination> results = new ConcurrentLinkedQueue<>();
        private final Deque<PredictedValidationJob> validationQueue = new ArrayDeque<>();
        private final Set<BlockPos> queuedValidations = new HashSet<>();
        private final ConcurrentLinkedQueue<ResolvedPredictedValidation> validationResults = new ConcurrentLinkedQueue<>();
        private int inFlight;
        private boolean closed;
        private final Set<CompletableFuture<?>> running = ConcurrentHashMap.newKeySet();

        private void useSearchPlan(ExternalStationStructures.WorldPlan plan, boolean includeInternal) {
            long revision = stationConfigurationRevision();
            if (externalPlan == plan && this.includeInternal == includeInternal && configurationRevision == revision) return;
            requests.clear();
            externalPlan = plan;
            this.includeInternal = includeInternal;
            configurationRevision = revision;
        }

        private synchronized <T> void deliver(CompletableFuture<T> future, java.util.Queue<T> queue) {
            if (closed) { future.cancel(false); return; }
            running.add(future);
            future.whenComplete((result, failure) -> {
                synchronized (this) {
                    running.remove(future);
                    if (!closed && failure == null) queue.add(result);
                }
            });
        }

        private synchronized void close() {
            closed = true;
            requests.clear(); validationQueue.clear(); queuedValidations.clear();
            for (var future : List.copyOf(running)) future.cancel(false);
            running.clear(); results.clear(); validationResults.clear();
        }

        private boolean enqueueValidation(PredictedValidationJob job) {
            if (!queuedValidations.add(job.anchor())) return true;
            validationQueue.addLast(job);
            return true;
        }

        private PredictedValidationJob pollValidation() {
            PredictedValidationJob job = validationQueue.pollFirst();
            if (job != null && job.external() == null) queuedValidations.remove(job.anchor());
            return job;
        }
    }

    private static List<StationPlacement> stationPlacements(ServerLevel level) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        List<StationPlacement> result = new ArrayList<>();
        addStationPlacement(result, registry.get(FREIGHT_STATION_SET_KEY), true);
        addStationPlacement(result, registry.get(LEGACY_FREIGHT_STATIONS_SET_KEY), false);
        addStationPlacement(result, registry.get(LEGACY_FREIGHT_STATION_SET_KEY), false);
        return result;
    }

    private static void addStationPlacement(List<StationPlacement> result, StructureSet set, boolean strictTerrain) {
        if (set != null && set.placement() instanceof RandomSpreadStructurePlacement placement) {
            result.add(new StationPlacement(placement, strictTerrain));
        }
    }

    private record StationPlacement(RandomSpreadStructurePlacement placement, boolean strictTerrain) {}

    private static ChunkPos potentialStationChunk(ServerLevel level, RandomSpreadStructurePlacement placement,
                                                  int regionX, int regionZ) {
        // 原版接口接收区块坐标，内部才除以 spacing；区域坐标必须先还原，不能被重复整除。
        return placement.getPotentialStructureChunk(level.getSeed(),
                regionX * placement.spacing(), regionZ * placement.spacing());
    }

    /** 默认世界、数据包和订单预测共用同一套平台支撑与地形高度判定。 */
    public static int stationSurfaceY(Structure.GenerationContext context, int centerX, int centerZ) {
        int bottomY = FreightStationTerrain.surfaceY(
                (x, z) -> context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        context.heightAccessor(), context.randomState()),
                (x, z) -> context.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                        context.heightAccessor(), context.randomState()),
                centerX, centerZ, context.heightAccessor().getMinBuildHeight(), context.heightAccessor().getMaxBuildHeight());
        WildStationTemplateService.Layout layout = WildStationTemplateService.layout("default.nbt");
        return bottomY == Integer.MIN_VALUE || layout == null ? bottomY : layout.coreYAtBottom(bottomY);
    }

    /** 为真实结构在原候选区块附近确定一个可生成的最终站点坐标。 */
    public static BlockPos stationSite(Structure.GenerationContext context, ChunkPos candidateChunk) {
        WildStationTemplateService.Plan plan = stationPlan(context, candidateChunk);
        return plan == null ? null : plan.anchor();
    }

    public static WildStationTemplateService.Plan stationPlan(Structure.GenerationContext context,
                                                               ChunkPos candidateChunk) {
        return stationPlan(context, candidateChunk, false);
    }

    public static WildStationTemplateService.Plan stationPlan(Structure.GenerationContext context,
                                                               ChunkPos candidateChunk, boolean defaultStructure) {
        WildStationStructureConfig.Entry selected = WildStationTemplateService.select(context.seed(), candidateChunk);
        if (selected == null) return null;
        LevelHeightAccessor level = context.heightAccessor();
        // Natural structure starts receive a ProtoChunk whose height accessor is the server dimension.
        if (level instanceof net.minecraft.world.level.chunk.ChunkAccess chunk)
            level = ((cn.blockforge.generated.createareofreight.mixin.worldgen.ChunkAccessAccessor) chunk)
                    .aerofreight$getLevelHeightAccessor();
        if (level instanceof WorldGenLevel world && !selected.allowsDimension(world.getLevel().dimension().location(), defaultStructure))
            return null;
        WildStationTemplateService.Layout layout = WildStationTemplateService.layout(selected.file());
        if (layout == null) return null;
        BlockPos anchor = cachedStationSite(context.seed(), candidateChunk, context.randomState(), false,
                (x, z) -> context.chunkGenerator().getFirstFreeHeight(x, z,
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, context.heightAccessor(), context.randomState()),
                (x, z) -> context.chunkGenerator().getFirstFreeHeight(x, z,
                        Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()),
                context.heightAccessor().getMinBuildHeight(), context.heightAccessor().getMaxBuildHeight(), layout);
        return anchor == null || !selected.allowsBiome(biomeAt(context.biomeSource(), context.randomState(), anchor), defaultStructure)
                ? null : new WildStationTemplateService.Plan(anchor, selected.file(), layout);
    }

    private static net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biomeAt(
            BiomeSource source, RandomState randomState, BlockPos anchor) {
        return source.getNoiseBiome(QuartPos.fromBlock(anchor.getX()), QuartPos.fromBlock(anchor.getY()),
                QuartPos.fromBlock(anchor.getZ()), randomState.sampler());
    }

    /**
     * 与真正结构生成使用同一高度规则的候选点查询，供订单网络发现复用。
     * 高度访问只取世界建筑范围用于噪声钳制，因此不传活跃 ServerLevel：该查询是纯噪声计算，
     * 不会加载或生成任何区块，可安全在后台发现线程上执行。
     */
    public static int stationSurfaceY(ServerLevel level, int centerX, int centerZ) {
        var source = level.getChunkSource();
        return stationSurfaceY(source.getGenerator(), source.randomState(),
                level.getMinBuildHeight(), level.getMaxBuildHeight(), centerX, centerZ);
    }

    private static int stationSurfaceY(ChunkGenerator generator, net.minecraft.world.level.levelgen.RandomState randomState,
                                       int minBuildHeight, int maxBuildHeight, int centerX, int centerZ) {
        LevelHeightAccessor heightRange = LevelHeightAccessor.create(minBuildHeight,
                maxBuildHeight - minBuildHeight);
        int bottomY = FreightStationTerrain.surfaceY(
                (x, z) -> generator.getFirstFreeHeight(x, z, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        heightRange, randomState),
                (x, z) -> generator.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                        heightRange, randomState),
                centerX, centerZ, minBuildHeight, maxBuildHeight);
        WildStationTemplateService.Layout layout = WildStationTemplateService.layout("default.nbt");
        return bottomY == Integer.MIN_VALUE || layout == null ? bottomY : layout.coreYAtBottom(bottomY);
    }

    private static BlockPos stationSite(ServerLevel level, ChunkPos candidateChunk, boolean defaultStructure) {
        WildStationStructureConfig.Entry selected = WildStationTemplateService.select(level.getSeed(), candidateChunk);
        if (selected == null || !selected.allowsDimension(level.dimension().location(), defaultStructure)) return null;
        WildStationTemplateService.Layout layout = WildStationTemplateService.layout(selected.file());
        if (layout == null) return null;
        var source = level.getChunkSource();
        LevelHeightAccessor heightRange = LevelHeightAccessor.create(level.getMinBuildHeight(),
                level.getMaxBuildHeight() - level.getMinBuildHeight());
        BlockPos anchor = cachedStationSite(level.getSeed(), candidateChunk, source.randomState(), !level.getServer().isSameThread(),
                (x, z) -> source.getGenerator().getFirstFreeHeight(x, z,
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, heightRange, source.randomState()),
                (x, z) -> source.getGenerator().getFirstFreeHeight(x, z,
                        Heightmap.Types.OCEAN_FLOOR_WG, heightRange, source.randomState()),
                level.getMinBuildHeight(), level.getMaxBuildHeight(), layout);
        if (anchor == null) return null;
        var biome = biomeAt(source.getGenerator().getBiomeSource(), source.randomState(), anchor);
        ResourceLocation structureId = id(defaultStructure ? "freight_station_network" : "freight_station");
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(structureId);
        return selected.allowsBiome(biome, defaultStructure) && (structure == null || structure.biomes().contains(biome))
                ? anchor : null;
    }

    private static BlockPos cachedStationSite(long seed, ChunkPos candidate,
            net.minecraft.world.level.levelgen.RandomState randomState, boolean mayWait,
            IntBinaryOperator surfaceHeight, IntBinaryOperator solidHeight, int minimum, int maximum,
            WildStationTemplateService.Layout layout) {
        StationSiteCache<SiteKey, BlockPos> cache;
        synchronized (SITE_CACHES) {
            cache = SITE_CACHES.computeIfAbsent(randomState, ignored -> new StationSiteCache<>(MAX_SEEDED_STATION_CACHE_ENTRIES));
        }
        return cache.resolve(new SiteKey(seed, candidate.toLong(), minimum, maximum, layout),
                () -> resolveStationSite(seed, candidate, surfaceHeight, solidHeight, minimum, maximum, layout), mayWait);
    }

    private static BlockPos resolveStationSite(long seed, ChunkPos candidateChunk,
                                               IntBinaryOperator surfaceHeight, IntBinaryOperator solidHeight,
                                               int minBuildHeight, int maxBuildHeight,
                                               WildStationTemplateService.Layout layout) {
        // A single candidate probes overlapping footprints. Preserve the exact algorithm but sample
        // each height type at each coordinate only once during this resolution.
        surfaceHeight = StationSiteCache.memoizedHeight(surfaceHeight);
        solidHeight = StationSiteCache.memoizedHeight(solidHeight);
        int baseX = stationAnchorX(seed, candidateChunk);
        int baseZ = stationAnchorZ(seed, candidateChunk);
        for (int[] rawOffset : STATION_SITE_OFFSETS) {
            long offset = transformStationOffset(seed, candidateChunk, rawOffset);
            int x = baseX + (int) (offset >> 32);
            int z = baseZ + (int) offset;
            if (!FreightStationTerrain.isPromising(surfaceHeight, solidHeight,
                    x, z, minBuildHeight, maxBuildHeight, layout)) continue;
            int bottomY = FreightStationTerrain.surfaceY(surfaceHeight, solidHeight,
                    x, z, minBuildHeight, maxBuildHeight, layout);
            if (bottomY != Integer.MIN_VALUE) return new BlockPos(x, layout.coreYAtBottom(bottomY), z);
        }
        return null;
    }

    /** 返回候选站点坐标；命中缓存直接返回，未命中时在缓存锁之外解析一次并写回。 */
    private static BlockPos seededStationCandidate(ServerLevel level, RandomSpreadStructurePlacement placement,
                                                   int regionX, int regionZ, boolean strictTerrain) {
        SeededStationDiscoveryCache cache = seededStationCache(level);
        SeededStationDiscoveryCache.RegionKey key = new SeededStationDiscoveryCache.RegionKey(
                regionX, regionZ, placement, strictTerrain);
        BlockPos cached = cache.get(key);
        if (cached != null || cache.containsKey(key)) return cached;
        BlockPos candidate = resolveSeededStationCandidate(level, placement, regionX, regionZ, strictTerrain);
        cache.put(key, candidate);
        return candidate;
    }

    private static SeededStationDiscoveryCache seededStationCache(ServerLevel level) {
        synchronized (SEEDED_STATION_CACHES) {
            return SEEDED_STATION_CACHES.computeIfAbsent(level,
                    ignored -> new SeededStationDiscoveryCache(MAX_SEEDED_STATION_CACHE_ENTRIES));
        }
    }

    /** 配置热加载后重新计算理论站点、结构选择和目的地距离。 */
    public static void clearConfigurationCaches() {
        SITE_CONFIGURATION_REVISION.incrementAndGet();
        synchronized (SITE_CACHES) { SITE_CACHES.clear(); }
        synchronized (SEEDED_STATION_CACHES) {
            SEEDED_STATION_CACHES.clear();
        }
    }

    /**
     * 在缓存锁之外执行一次完整地形高度筛选；解析过程可达数百毫秒，绝不能在持锁期间进行，
     * 否则后台解析会把主线程的缓存探测一起卡住。并发重复解析的结果确定一致，直接覆盖即可。
     */
    private static BlockPos resolveSeededStationCandidate(ServerLevel level, RandomSpreadStructurePlacement placement,
                                                          int regionX, int regionZ, boolean strictTerrain) {
        ChunkPos candidateChunk = potentialStationChunk(level, placement, regionX, regionZ);
        return stationSite(level, candidateChunk, strictTerrain);
    }

    private static final class SeededStationDiscoveryCache {
        private final Map<RegionKey, BlockPos> entries;

        private SeededStationDiscoveryCache(int maxEntries) {
            entries = new LinkedHashMap<>(maxEntries, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<RegionKey, BlockPos> eldest) {
                    return size() > maxEntries;
                }
            };
        }

        private synchronized BlockPos get(RegionKey key) {
            return entries.get(key);
        }

        private synchronized boolean containsKey(RegionKey key) {
            return entries.containsKey(key);
        }

        private synchronized void put(RegionKey key, BlockPos value) {
            entries.put(key, value);
        }

        private record RegionKey(int regionX, int regionZ, RandomSpreadStructurePlacement placement,
                                 boolean strictTerrain) {}
    }

    /** 每个服务器世界的站点维护入口，由 ServerEvents 在服务器 tick 中调用。 */
    public static void tickServerLevel(ServerLevel level) {
        // 先处理并行结构生成线程投递的登记，再执行每秒一次的订单维护。
        StationServices.registrations().drain(level);
        CargoIndexService.tick(level);
        StationServices.data().playerStations(level).tickPlatformIntegrity(level);
        if (level.getGameTime() % 200L == 0L) {
            DispatchStationBlock.cleanupExpiredAcceptedOrders(level);
        }
        StationServices.data().playerStations(level).tick(level);
        RouteStationData.get(level).tick(level);
        StationWorldData data = StationServices.data().wildStations(level);
        if (!canDiscoverInternalStations(level) && ExternalStationStructures.world(level).isEmpty()
                && data.stationCount() == 0) return;
        // 候选地形筛选在后台线程完成后回到这里按预算登记；主线程不再同步扫描邻域。
        pumpDestinationDiscovery(level);
        // 不再依据核心附近的偏移方块补建旧版结构。相邻手动核心可能恰好落在
        // 旧版偏移位置，继续执行会清空并重建北侧核心，导致南侧核心无法破坏。
        // 订单刷新预算按真实 tick 执行；每个世界每 tick 最多维护 8 个野外站和 8 个玩家站。
        data.tick(level);
    }

    /**
     * 按候选缓存同时确认站点坐标并取得配置模板，避免先校验一次地形、随后又为模板重复计算。
     */
    private static String knownStationTemplateFile(ServerLevel level, BlockPos anchor) {
        ChunkPos chunk = new ChunkPos(anchor);
        for (StationPlacement stationPlacement : stationPlacements(level)) {
            RandomSpreadStructurePlacement placement = stationPlacement.placement();
            int centerRegionX = Math.floorDiv(chunk.x, placement.spacing());
            int centerRegionZ = Math.floorDiv(chunk.z, placement.spacing());
            int regionRadius = stationRegionSearchRadius(placement);
            for (int regionX = centerRegionX - regionRadius; regionX <= centerRegionX + regionRadius; regionX++) {
                for (int regionZ = centerRegionZ - regionRadius; regionZ <= centerRegionZ + regionRadius; regionZ++) {
                    ChunkPos candidateChunk = potentialStationChunk(level, placement, regionX, regionZ);
                    if (!isStationSearchCoordinate(level.getSeed(), candidateChunk, anchor)) continue;
                    BlockPos expected = seededStationCandidate(level, placement, regionX, regionZ,
                            stationPlacement.strictTerrain());
                    if (!anchor.equals(expected)) continue;
                    WildStationStructureConfig.Entry selected = WildStationTemplateService.select(
                            level.getSeed(), candidateChunk);
                    return selected == null ? null : selected.file();
                }
            }
        }
        return null;
    }

    /**
     * 放置机械动力蓝图，并把站点功能继续挂接到蓝图中的 dispatch_station 核心。
     * StructurePiece 可能跨区块回调，因此使用当前 chunkBox 限制模板写入范围。
     */
    public static void buildStation(WorldGenLevel level, BlockPos center, BoundingBox chunkBox,
                                    RandomSource random, boolean worldGeneration) {
        String templateFile = stationTemplateFile(level.getLevel(), center);
        buildStation(level, center, chunkBox, random, worldGeneration, templateFile);
    }

    public static void buildStation(WorldGenLevel level, BlockPos center, BoundingBox chunkBox,
                                    RandomSource random, boolean worldGeneration, String templateFile) {
        int flags = worldGeneration ? Block.UPDATE_NONE : Block.UPDATE_CLIENTS;
        FreightStationPlacement.prepareGround(level, center, templateFile, chunkBox, flags);
        WildStationTemplateService.place(level, center, templateFile, chunkBox, flags, random);
    }

    public static String stationTemplateFile(ServerLevel level, BlockPos anchor) {
        String configured = knownStationTemplateFile(level, anchor);
        return configured == null ? "default.nbt" : configured;
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static void celebrate(ServerLevel level, BlockPos pos) {
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.FIREWORK,
                pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                18, 0.8, 0.6, 0.8, 0.08);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                12, 0.7, 0.4, 0.7, 0.05);
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP,
                net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.15f);
    }
}
