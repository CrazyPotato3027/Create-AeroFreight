// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.RouteStationData;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.block.CargoGeneratorMenu;
import cn.blockforge.generated.createareofreight.block.CargoListMenu;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.ModifierCargoCollision;
import cn.blockforge.generated.createareofreight.block.WildStationPlatformCache;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.infrastructure.config.ModConfigs;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.CargoTemplateService;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.WildStationTemplateService;
import cn.blockforge.generated.createareofreight.api.event.CargoDamageCause;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import cn.blockforge.generated.createareofreight.admin.AdminOrderEditorMenu;
import cn.blockforge.generated.createareofreight.item.FreightManifestMenu;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.common.util.TriState;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** 将 NeoForge 服务器事件转换为模组应用入口。 */
public final class ServerEvents {
    private static final int ADMIN_PERMISSION_LEVEL = 2;
    // Command spelling is independent of the persistent registry namespace.
    private static final String COMMAND_ROOT = "create_aerofreight";

    // Load events can precede FULL status. Transfer coordinates only, then check on the server tick.
    private static final Map<ServerLevel, Map<Long, Boolean>> STATION_CHUNK_CHANGES = new WeakHashMap<>();

    private ServerEvents() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener(cn.blockforge.generated.createareofreight.infrastructure.minecraft.ExternalStationStructures::addReloadListener);
        gameBus.addListener((net.neoforged.neoforge.event.server.ServerAboutToStartEvent event) -> {
            var server = event.getServer();
            server.registryAccess().registries().forEach(entry ->
                    cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(entry.value()));
            cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.migrateWorld(
                    server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT));
            WildStationTemplateService.preloadConfigured();
        });
        gameBus.addListener(ServerEvents::onRegisterCommands);
        gameBus.addListener(ServerEvents::onServerTick);
        gameBus.addListener((LevelEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level) CargoIndexService.observeCargoRemovals(level);
        });
        // Some loaders can initialize the container after the level-load event.
        gameBus.addListener((LevelTickEvent.Pre event) -> {
            if (event.getLevel() instanceof ServerLevel level) CargoIndexService.observeCargoRemovals(level);
        });
        gameBus.addListener(ServerEvents::onPlayerLoggedIn);
        gameBus.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent event) ->
                cn.blockforge.generated.createareofreight.infrastructure.config.RewardPresetFileConfig.start(event.getServer()));
        gameBus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                cn.blockforge.generated.createareofreight.infrastructure.config.RewardPresetFileConfig.stop());
        gameBus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                DisplayConfigSyncService.clear());
        gameBus.addListener((net.neoforged.neoforge.event.level.LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                synchronized (STATION_CHUNK_CHANGES) {
                    STATION_CHUNK_CHANGES.remove(level);
                }
                StationDisplayRefresh.unload(level);
                cn.blockforge.generated.createareofreight.bootstrap.StationServices.registrations().unload(level);
                GeneratedMod.clearDestinationDiscoveries(level);
                cn.blockforge.generated.createareofreight.infrastructure.minecraft.ExternalStationStructures.unload(level);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level
                    && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk
                    && java.util.Arrays.stream(chunk.getSections()).anyMatch(section ->
                            section.maybeHas(state -> state.is(GeneratedMod.DISPATCH_STATION.get())
                                    || state.is(GeneratedMod.ROUTE_DISPATCH_STATION.get())))) {
                // Only inspect palettes here: never read a neighbouring chunk on a loading thread.
                cn.blockforge.generated.createareofreight.bootstrap.StationServices.registrations()
                        .chunkLoaded(level, chunk.getPos());
            }
        });
        gameBus.addListener(ServerEvents::onPlayerLoggedOut);
        gameBus.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel level
                    && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk) {
                synchronized (STATION_CHUNK_CHANGES) {
                    STATION_CHUNK_CHANGES.computeIfAbsent(level, key -> new HashMap<>()).put(chunk.getPos().toLong(), true);
                }
                StationDisplayRefresh.chunkLoaded(level, chunk);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                long chunkKey = event.getChunk().getPos().toLong();
                synchronized (STATION_CHUNK_CHANGES) {
                    STATION_CHUNK_CHANGES.computeIfAbsent(level, key -> new HashMap<>()).put(chunkKey, false);
                }
                StationDisplayRefresh.chunkUnloaded(level, chunkKey);
            }
        });
        gameBus.addListener(ServerEvents::onPlayerDeath);
        gameBus.addListener(ServerEvents::onPlayerClone);
        gameBus.addListener(ServerEvents::onPlayerRespawn);
        // LOWEST 且不接收已取消事件，确保货物损坏通知只对应最终仍会执行的玩家破坏。
        gameBus.addListener(EventPriority.LOWEST, false, ServerEvents::onBlockBreak);
        gameBus.addListener(ServerEvents::onBlockPlace);
        gameBus.addListener(ServerEvents::onManifestBurnerInteract);
    }

    /** 在旧玩家实体停止跟踪 Sable 物理体之前建立短时保护。 */
    private static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CargoIndexService.retainOwnerCargosDuringRespawn(player.getServer(), player.getUUID());
        }
    }

    /** 玩家死亡重生会替换 ServerPlayer 实体，必须显式迁移模组自己的进行中订单。 */
    private static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer original
                && event.getEntity() instanceof ServerPlayer replacement) {
            DispatchStationBlock.copyActiveOrders(original, replacement);
        }
    }

    /** 新玩家实体已经建立后再短暂保留票据，覆盖 Sable 重建跟踪关系的收尾窗口。 */
    private static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CargoIndexService.scheduleOwnerCargoRelease(player.getServer(), player.getUUID(),
                    CargoIndexService.RESPAWN_TRACKING_SETTLE_TICKS);
        }
    }

    /** 玩家在死亡界面退出服务器时停止长期续期，并给保存/卸载流程留出短暂收尾时间。 */
    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CargoIndexService.scheduleOwnerCargoRelease(player.getServer(), player.getUUID(),
                    CargoIndexService.RESPAWN_TRACKING_SETTLE_TICKS);
        }
    }

    /** 处理玩家离线期间因掉入虚空而失效的订单，并在登录后补发红色提示。 */
    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && player.level() instanceof ServerLevel level) {
            try {
                DispatchStationBlock.validatePlayerOrderData(player);
            } catch (IllegalStateException exception) {
                com.mojang.logging.LogUtils.getLogger().error("Refused incompatible freight orders for player {}",
                        player.getUUID(), exception);
                player.connection.disconnect(Component.translatable(
                        "message.create_aerofreight.incompatible_order_data", exception.getMessage()));
                return;
            }
            DispatchStationBlock.activeOrders(level, player);
            DisplayConfigSyncService.send(player);
        }
    }

    /** 被玩家挖掘的已绑定燃烧室会额外返还一份货运清单，作为可逆的解绑方式。 */
    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel cargoLevel
                && Sable.HELPER.getContaining(cargoLevel, event.getPos()) instanceof ServerSubLevel cargo
                && event.getPlayer() instanceof ServerPlayer cargoPlayer) {
            FreightLifecycleEvents.postCargoDamaged(cargo, event.getPos(), event.getState(),
                    cargoPlayer, CargoDamageCause.PLAYER_BREAK);
        }
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        WildStationPlatformCache.invalidateNear(level, event.getPos());
        if (!(level.getBlockEntity(event.getPos())
                instanceof cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess burner)
                || !burner.createAeroFreight$isManifestKeeper()) return;
        net.minecraft.world.level.block.Block.popResource(level, event.getPos(),
                GeneratedMod.FREIGHT_MANIFEST.get().getDefaultInstance());
    }

    private static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            WildStationPlatformCache.invalidateNear(level, event.getPos());
        }
    }

    /** 已连接货运清单的燃烧室用普通右键直接打开持有者的货运清单。 */
    private static void onManifestBurnerInteract(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel().getBlockEntity(event.getPos())
                instanceof cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess burner)
                || !burner.createAeroFreight$isManifestKeeper()) return;

        // 绑定后的燃烧室是货运清单终端，不再把任意右键交互交给 Create，
        // 因而燃料、燃烧室升级物品和其它物品都不能改变其状态。
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof ServerPlayer serverPlayer) {
            FreightManifestMenu.openFor(serverPlayer);
        }
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(adminCommand("spawn_cargo")
                .executes(context -> openCargoGenerator(context.getSource())));
        dispatcher.register(adminCommand("clear_cargos")
                .then(Commands.literal("all")
                        .executes(context -> clearAllCargos(context.getSource())))
                .then(Commands.literal("orphaned")
                        .executes(context -> clearOrphanedCargos(context.getSource())))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> clearPlayerCargos(context.getSource(),
                                EntityArgument.getPlayer(context, "player")))));
        dispatcher.register(adminCommand("list_cargos")
                .executes(context -> listCargos(context.getSource(), 1))
                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(context -> listCargos(context.getSource(),
                                IntegerArgumentType.getInteger(context, "page"))))
                .then(Commands.argument("player", StringArgumentType.word())
                        .executes(context -> listPlayerCargos(context.getSource(),
                                StringArgumentType.getString(context, "player"), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(context -> listPlayerCargos(context.getSource(),
                                        StringArgumentType.getString(context, "player"),
                                        IntegerArgumentType.getInteger(context, "page"))))));
        dispatcher.register(adminCommand("cargo_info")
                .executes(context -> cargoInfoLookedAt(context.getSource()))
                .then(Commands.argument("uuid", UuidArgument.uuid())
                        .executes(context -> cargoInfo(context.getSource(),
                                UuidArgument.getUuid(context, "uuid")))));
        dispatcher.register(adminCommand("clear_cargo")
                .then(Commands.argument("uuid", UuidArgument.uuid())
                        .executes(context -> clearCargo(context.getSource(),
                                UuidArgument.getUuid(context, "uuid")))));
        dispatcher.register(adminCommand(COMMAND_ROOT)
                .then(Commands.literal("editor")
                        .executes(context -> openAdminOrderEditor(context.getSource())))
                .then(Commands.literal("reload_config")
                        .executes(context -> reloadConfig(context.getSource())))
                .then(Commands.literal("spawn_cargo")
                        .executes(context -> openCargoGenerator(context.getSource())))
                .then(Commands.literal("clear_cargos")
                        .then(Commands.literal("all")
                                .executes(context -> clearAllCargos(context.getSource())))
                        .then(Commands.literal("orphaned")
                                .executes(context -> clearOrphanedCargos(context.getSource())))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> clearPlayerCargos(context.getSource(),
                                        EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("list_cargos")
                        .executes(context -> listCargos(context.getSource(), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(context -> listCargos(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "page"))))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(context -> listPlayerCargos(context.getSource(),
                                        StringArgumentType.getString(context, "player"), 1))
                                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                        .executes(context -> listPlayerCargos(context.getSource(),
                                                StringArgumentType.getString(context, "player"),
                                                IntegerArgumentType.getInteger(context, "page"))))))
                .then(Commands.literal("cargo_info")
                        .executes(context -> cargoInfoLookedAt(context.getSource()))
                        .then(Commands.argument("uuid", UuidArgument.uuid())
                                .executes(context -> cargoInfo(context.getSource(),
                                        UuidArgument.getUuid(context, "uuid")))))
                .then(Commands.literal("clear_cargo")
                        .then(Commands.argument("uuid", UuidArgument.uuid())
                                .executes(context -> clearCargo(context.getSource(),
                                        UuidArgument.getUuid(context, "uuid"))))));
    }

    /** 所有根指令统一从该入口创建，后续新增指令默认继承管理员权限。 */
    private static LiteralArgumentBuilder<CommandSourceStack> adminCommand(String name) {
        return Commands.literal(name).requires(source -> source.hasPermission(ADMIN_PERMISSION_LEVEL));
    }

    private static int reloadConfig(CommandSourceStack source) {
        ModConfigs.ReloadResult result = ModConfigs.reloadAll();
        if (!result.success()) {
            source.sendFailure(Component.translatable(
                    "command.create_aerofreight.reload_config.failure",
                    cn.blockforge.generated.createareofreight.LocalizedMessages.component(result.detail())));
            return 0;
        }

        RewardServices.clearConfigurationCaches();
        CargoTemplateService.clearCache();
        WildStationTemplateService.clearCache();
        WildStationTemplateService.preloadConfigured();
        GeneratedMod.clearConfigurationCaches();
        source.sendSuccess(() -> Component.translatable(
                "command.create_aerofreight.reload_config.success", result.loadedFiles()), true);
        return result.loadedFiles();
    }

    private static int openAdminOrderEditor(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("command.create_aerofreight.player_only"));
            return 0;
        }
        if (!AdminOrderEditorMenu.open(player)) {
            source.sendFailure(Component.translatable("command.create_aerofreight.admin_only"));
            return 0;
        }
        return 1;
    }

    private static int openCargoGenerator(CommandSourceStack source) {
        if (!source.hasPermission(ADMIN_PERMISSION_LEVEL)) {
            source.sendFailure(Component.translatable("command.create_aerofreight.admin_only"));
            return 0;
        }
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("command.create_aerofreight.player_only"));
            return 0;
        }
        if (!player.isCreative()) {
            source.sendFailure(Component.translatable("command.create_aerofreight.creative_only"));
            return 0;
        }
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, menuPlayer) -> CargoGeneratorMenu.server(containerId, inventory, menuPlayer),
                Component.translatable("screen.create_aerofreight.cargo_generator_title")));
        return 1;
    }

    private static int clearAllCargos(CommandSourceStack source) {
        if (!source.hasPermission(ADMIN_PERMISSION_LEVEL)) {
            source.sendFailure(Component.translatable("command.create_aerofreight.admin_only"));
            return 0;
        }
        CargoIndexService.ClearResult result = CargoIndexService.clearAll(source.getServer());
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.clear_cargos.success",
                result.indexed(), result.loaded(), result.holding(), result.activeOrders()), true);
        return Math.max(1, result.indexed());
    }

    private static int clearPlayerCargos(CommandSourceStack source, ServerPlayer player) {
        if (!source.hasPermission(ADMIN_PERMISSION_LEVEL)) {
            source.sendFailure(Component.translatable("command.create_aerofreight.admin_only"));
            return 0;
        }
        CargoIndexService.ClearResult result = CargoIndexService.clearOwner(source.getServer(), player.getUUID());
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.clear_cargos.player.success",
                player.getGameProfile().getName(), result.indexed(), result.loaded(), result.holding(),
                result.activeOrders()), true);
        return Math.max(1, result.indexed());
    }

    private static int clearOrphanedCargos(CommandSourceStack source) {
        if (!source.hasPermission(ADMIN_PERMISSION_LEVEL)) {
            source.sendFailure(Component.translatable("command.create_aerofreight.admin_only"));
            return 0;
        }
        CargoIndexService.ClearResult result = CargoIndexService.clearOrphaned(source.getServer());
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.clear_cargos.orphaned.success",
                result.indexed(), result.loaded(), result.holding()), true);
        return Math.max(1, result.indexed());
    }

    private static int listCargos(CommandSourceStack source, int page) {
        if (source.getEntity() instanceof ServerPlayer player) {
            if (CargoListMenu.open(player, page, null, "")) return 1;
            int pageCount = Math.max(1, (CargoIndexService.list(source.getServer()).size()
                    + CargoListMenu.PAGE_SIZE - 1) / CargoListMenu.PAGE_SIZE);
            source.sendFailure(Component.translatable("command.create_aerofreight.list_cargos.page_out_of_range",
                    page, pageCount));
            return 0;
        }
        return showCargoPage(source, CargoIndexService.list(source.getServer()), page, null);
    }

    private static int listPlayerCargos(CommandSourceStack source, String playerName, int page) {
        var online = source.getServer().getPlayerList().getPlayerByName(playerName);
        var profile = online == null ? source.getServer().getProfileCache().get(playerName)
                : java.util.Optional.of(online.getGameProfile());
        if (profile.isEmpty()) {
            source.sendFailure(Component.translatable("command.create_aerofreight.list_cargos.player_not_found",
                    playerName));
            return 0;
        }
        if (source.getEntity() instanceof ServerPlayer player) {
            if (CargoListMenu.open(player, page, profile.get().getId(), profile.get().getName())) return 1;
            int pageCount = Math.max(1, (CargoIndexService.list(source.getServer(), profile.get().getId()).size()
                    + CargoListMenu.PAGE_SIZE - 1) / CargoListMenu.PAGE_SIZE);
            source.sendFailure(Component.translatable("command.create_aerofreight.list_cargos.page_out_of_range",
                    page, pageCount));
            return 0;
        }
        return showCargoPage(source, CargoIndexService.list(source.getServer(), profile.get().getId()), page,
                profile.get().getName());
    }

    private static int showCargoPage(CommandSourceStack source, java.util.List<CargoIndexService.CargoView> cargos,
                                     int page, String playerName) {
        if (cargos.isEmpty()) {
            source.sendSuccess(() -> playerName == null
                    ? Component.translatable("command.create_aerofreight.list_cargos.empty")
                    : Component.translatable("command.create_aerofreight.list_cargos.player_empty", playerName), false);
            return 1;
        }
        final int pageSize = 10;
        int pageCount = (cargos.size() + pageSize - 1) / pageSize;
        if (page > pageCount) {
            source.sendFailure(Component.translatable("command.create_aerofreight.list_cargos.page_out_of_range",
                    page, pageCount));
            return 0;
        }
        source.sendSuccess(() -> playerName == null
                ? Component.translatable("command.create_aerofreight.list_cargos.header",
                        cargos.size(), page, pageCount)
                : Component.translatable("command.create_aerofreight.list_cargos.player_header",
                        playerName, cargos.size(), page, pageCount), false);
        int first = (page - 1) * pageSize;
        int end = Math.min(cargos.size(), first + pageSize);
        for (int i = first; i < end; i++) {
            int number = i + 1;
            CargoIndexService.CargoView cargo = cargos.get(i);
            source.sendSuccess(() -> Component.translatable("command.create_aerofreight.list_cargos.entry",
                    number, cargo.dimension().toString(), cargo.record().uuid().toString(),
                    valueOrDash(cargo.record().orderId()), valueOrDash(cargo.record().cargoType()),
                    ownerDisplay(source, cargo.record().owner()),
                    Component.translatable(cargo.state().translationKey()),
                    positionDisplay(cargo.record().unloadPosition())), false);
        }
        if (pageCount > 1) {
            String command = playerName == null ? "/list_cargos <页码>"
                    : "/list_cargos " + playerName + " <页码>";
            source.sendSuccess(() -> Component.translatable("command.create_aerofreight.list_cargos.page_hint", command), false);
        }
        return end - first;
    }

    private static Object ownerDisplay(CommandSourceStack source, java.util.UUID owner) {
        if (owner == null) return "-";
        return source.getServer().getProfileCache().get(owner)
                .map(profile -> profile.getName() + " (" + owner + ")")
                .orElse(owner.toString());
    }

    private static int cargoInfoLookedAt(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("command.create_aerofreight.player_only"));
            return 0;
        }
        CargoIndexService.CargoView cargo = CargoIndexService.findLookedAt(player, 128.0D);
        if (cargo == null) {
            source.sendFailure(Component.translatable("command.create_aerofreight.cargo_info.not_looking"));
            return 0;
        }
        return cargoInfo(source, cargo.record().uuid());
    }

    private static int cargoInfo(CommandSourceStack source, java.util.UUID uuid) {
        CargoIndexService.CargoView cargo = CargoIndexService.find(source.getServer(), uuid);
        if (cargo == null) {
            source.sendFailure(Component.translatable("command.create_aerofreight.cargo_info.not_found", uuid.toString()));
            return 0;
        }
        var record = cargo.record();
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.cargo_info.header", uuid.toString()), false);
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.cargo_info.dimension",
                cargo.dimension().toString()), false);
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.cargo_info.status",
                Component.translatable(cargo.state().translationKey())), false);
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.cargo_info.order",
                valueOrDash(record.orderId())), false);
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.cargo_info.type",
                valueOrDash(record.cargoType())), false);
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.cargo_info.owner",
                ownerDisplay(source, record.owner())), false);
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.cargo_info.accepted_at",
                record.acceptedAt() <= 0L ? "-" : record.acceptedAt()), false);
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.cargo_info.unload_position",
                positionDisplay(record.unloadPosition())), false);
        return 1;
    }

    private static int clearCargo(CommandSourceStack source, java.util.UUID uuid) {
        CargoIndexService.ClearOneResult result = CargoIndexService.clearOne(source.getServer(), uuid);
        if (!result.found()) {
            source.sendFailure(Component.translatable("command.create_aerofreight.clear_cargo.not_found", uuid.toString()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.create_aerofreight.clear_cargo.success",
                uuid.toString(), result.dimension().toString(),
                Component.translatable(result.outcome().translationKey()),
                result.activeOrders()), true);
        return 1;
    }

    private static Object valueOrDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private static String positionDisplay(net.minecraft.core.BlockPos position) {
        return position == null ? "-" : position.getX() + ", " + position.getY() + ", " + position.getZ();
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        cn.blockforge.generated.createareofreight.application.order.OrderEconomyService.tick(event.getServer());
        DisplayConfigSyncService.tick(event.getServer());
        var levels = new java.util.ArrayList<ServerLevel>();
        event.getServer().getAllLevels().forEach(levels::add);
        // Share the registration budget and rotate the first world so one busy dimension cannot starve others.
        int first = levels.isEmpty() ? 0 : Math.floorMod(event.getServer().getTickCount(), levels.size());
        for (int i = 0; i < levels.size(); i++) {
            ServerLevel level = levels.get((first + i) % levels.size());
            Map<Long, Boolean> chunkChanges;
            synchronized (STATION_CHUNK_CHANGES) {
                chunkChanges = STATION_CHUNK_CHANGES.remove(level);
            }
            if (chunkChanges != null) {
                PlayerStationData data = PlayerStationData.get(level);
                StationWorldData wildStations = StationWorldData.get(level);
                RouteStationData routeStations = RouteStationData.get(level);
                chunkChanges.forEach((chunk, loaded) -> {
                    if (loaded) data.stationChunkLoaded(level, chunk);
                    else data.stationChunkUnloaded(chunk);
                    wildStations.stationChunkChanged(level, chunk, loaded);
                    routeStations.stationChunkChanged(chunk, loaded, level.getGameTime());
                });
            }
            GeneratedMod.tickServerLevel(level);
            ModifierCargoCollision.drain(level);
            StationDisplayRefresh.tick(level);
        }
    }
}
