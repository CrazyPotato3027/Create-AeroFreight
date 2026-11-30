// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.CargoLocateHighlightPayload;
import cn.blockforge.generated.createareofreight.PlatformGroupPayload;
import cn.blockforge.generated.createareofreight.PlayerOrderSyncPayload;
import cn.blockforge.generated.createareofreight.PlayerPlatformSyncPayload;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementConfig;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementPayload;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementResultPayload;
import cn.blockforge.generated.createareofreight.WaypointRequestPayload;
import cn.blockforge.generated.createareofreight.WaypointSyncPayload;
import cn.blockforge.generated.createareofreight.AdminOrderEditorPublishPayload;
import cn.blockforge.generated.createareofreight.admin.AdminOrderEditorService;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.block.PlayerPlatformMenu;
import cn.blockforge.generated.createareofreight.bootstrap.StationServices;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/** 集中声明网络协议及其 NeoForge 处理器。 */
public final class ModNetwork {
    private static final Logger LOGGER = LogUtils.getLogger();

    private ModNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(ModNetwork::onRegister);
    }

    private static void onRegister(RegisterPayloadHandlersEvent event) {
        event.registrar("station-delivery-7").optional()
                .playToClient(CargoLocateHighlightPayload.TYPE, CargoLocateHighlightPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> CargoLocateHighlightPayload.dispatchClient(payload)));
        cn.blockforge.generated.createareofreight.infrastructure.network.RoutePackets.register(event.registrar("station-delivery-7"));
        event.registrar("station-delivery-7")
                .playToServer(cn.blockforge.generated.createareofreight.StationLikePayload.TYPE,
                        cn.blockforge.generated.createareofreight.StationLikePayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player)
                                cn.blockforge.generated.createareofreight.application.station.StationStatisticsSync.like(player, payload);
                        }))
                .playToClient(cn.blockforge.generated.createareofreight.StationStatisticsPayload.TYPE,
                        cn.blockforge.generated.createareofreight.StationStatisticsPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                cn.blockforge.generated.createareofreight.StationStatisticsPayload.dispatchClient(payload)))
                .playToServer(cn.blockforge.generated.createareofreight.RewardDetailsRequestPayload.TYPE,
                        cn.blockforge.generated.createareofreight.RewardDetailsRequestPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (!(context.player() instanceof ServerPlayer player)) return;
                            PacketDistributor.sendToPlayer(player, new cn.blockforge.generated.createareofreight.RewardDetailsPayload(
                                    payload.containerId(), payload.requestId(),
                                    cn.blockforge.generated.createareofreight.application.reward.RewardDetailsService.handle(player, payload)));
                        }))
                .playToClient(cn.blockforge.generated.createareofreight.RewardDetailsPayload.TYPE,
                        cn.blockforge.generated.createareofreight.RewardDetailsPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                cn.blockforge.generated.createareofreight.RewardDetailsPayload.dispatchClient(payload)))
                .playToServer(cn.blockforge.generated.createareofreight.RewardImportRequestPayload.TYPE,
                        cn.blockforge.generated.createareofreight.RewardImportRequestPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (!(context.player() instanceof ServerPlayer player)) return;
                            var result = new net.minecraft.nbt.CompoundTag();
                            try {
                                result = cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService
                                        .handle(player, payload.containerId(), payload.request());
                            } catch (Exception exception) {
                                result.putString("error", cn.blockforge.generated.createareofreight.LocalizedMessages.detail(exception) == null
                                        ? cn.blockforge.generated.createareofreight.LocalizedMessages.text(
                                                "message.create_aerofreight.validation.import_failed", "无法导入主手物品")
                                        : cn.blockforge.generated.createareofreight.LocalizedMessages.detail(exception));
                            }
                            PacketDistributor.sendToPlayer(player, new cn.blockforge.generated.createareofreight.RewardImportResultPayload(
                                    payload.containerId(), result));
                        }))
                .playToClient(cn.blockforge.generated.createareofreight.RewardImportResultPayload.TYPE,
                        cn.blockforge.generated.createareofreight.RewardImportResultPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                cn.blockforge.generated.createareofreight.RewardImportResultPayload.dispatchClient(payload)))
                .playToClient(cn.blockforge.generated.createareofreight.ReturnOrderOriginsPayload.TYPE,
                        cn.blockforge.generated.createareofreight.ReturnOrderOriginsPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                cn.blockforge.generated.createareofreight.ReturnOrderOriginsPayload.dispatchClient(payload)))
                .playToClient(cn.blockforge.generated.createareofreight.DisplayConfigSyncPayload.TYPE,
                        cn.blockforge.generated.createareofreight.DisplayConfigSyncPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                cn.blockforge.generated.createareofreight.DisplayConfigSyncPayload.dispatchClient(payload)))
                .playToServer(PlatformGroupPayload.TYPE, PlatformGroupPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (!(context.player() instanceof ServerPlayer player)
                                    || !(player.level() instanceof ServerLevel level)) return;
                            BlockPos stationPos = payload.stationPos();
                            var data = StationServices.data().playerStations(level);
                            if (player.containerMenu instanceof PlayerPlatformMenu menu
                                    && menu.stationPos().equals(stationPos) && menu.canManage(player)
                                    && data.renameGroup(stationPos, payload.groupId(), payload.name())) {
                                PlayerPlatformMenu.syncOpenMenu(player, stationPos);
                            }
                        }))
                .playToClient(PlayerPlatformSyncPayload.TYPE, PlayerPlatformSyncPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> PlayerPlatformSyncPayload.dispatchClient(payload)))
                .playToServer(PlayerStationAnnouncementPayload.TYPE, PlayerStationAnnouncementPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (!(context.player() instanceof ServerPlayer player)
                                    || !(player.level() instanceof ServerLevel level)) return;
                            BlockPos stationPos = payload.stationPos();
                            if (!(player.containerMenu instanceof PlayerPlatformMenu menu)
                                    || !menu.stationPos().equals(stationPos) || !menu.canManage(player)) {
                                PacketDistributor.sendToPlayer(player, new PlayerStationAnnouncementResultPayload(
                                        false, cn.blockforge.generated.createareofreight.LocalizedMessages.text(
                                                "message.create_aerofreight.validation.platform_session", "平台管理会话已失效或没有权限"), ""));
                                return;
                            }
                            PlayerStationAnnouncementConfig.Validation validation =
                                    PlayerStationAnnouncementConfig.validate(payload.announcement());
                            if (!validation.success()) {
                                PacketDistributor.sendToPlayer(player, new PlayerStationAnnouncementResultPayload(
                                        false, validation.message(), payload.announcement()));
                                return;
                            }
                            var data = StationServices.data().playerStations(level);
                            if (!data.setAnnouncement(stationPos, validation.normalizedText(),
                                    payload.showLikes(), payload.showDeliveries())) {
                                PacketDistributor.sendToPlayer(player, new PlayerStationAnnouncementResultPayload(
                                        false, cn.blockforge.generated.createareofreight.LocalizedMessages.text(
                                                "message.create_aerofreight.validation.station_missing", "玩家配送站不存在"), payload.announcement()));
                                return;
                            }
                            LOGGER.info("玩家配送站公告已更新：操作者={}，UUID={}，维度={}，坐标={}，字符数={}，管理员代操作={}",
                                    player.getGameProfile().getName(), player.getUUID(), level.dimension().location(),
                                    stationPos, validation.normalizedText().codePointCount(
                                            0, validation.normalizedText().length()),
                                    !data.isOwner(stationPos, player.getUUID()));
                            PlayerPlatformMenu.syncOpenMenu(player, stationPos);
                            PacketDistributor.sendToPlayer(player, new PlayerStationAnnouncementResultPayload(
                                    true, cn.blockforge.generated.createareofreight.LocalizedMessages.text(
                                            "message.create_aerofreight.station_announcement_saved", "公告已保存"), validation.normalizedText()));
                        }))
                .playToClient(PlayerStationAnnouncementResultPayload.TYPE,
                        PlayerStationAnnouncementResultPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                PlayerStationAnnouncementResultPayload.dispatchClient(payload)))
                .playToClient(PlayerOrderSyncPayload.TYPE, PlayerOrderSyncPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> PlayerOrderSyncPayload.dispatchClient(payload)))
                .playToClient(WaypointSyncPayload.TYPE, WaypointSyncPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> WaypointSyncPayload.dispatchClient(payload)))
                .playToServer(WaypointRequestPayload.TYPE, WaypointRequestPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (!(context.player() instanceof ServerPlayer player)
                                    || !(player.level() instanceof ServerLevel)) return;
                            DispatchStationBlock.createWaypoint(player, payload.orderId());
                        }))
                .playToServer(AdminOrderEditorPublishPayload.TYPE, AdminOrderEditorPublishPayload.STREAM_CODEC,
                        (payload, context) -> context.enqueueWork(() -> {
                            if (!(context.player() instanceof ServerPlayer player)) return;
                            AdminOrderEditorService.PublishResult result =
                                    AdminOrderEditorService.publish(player, payload.snapshot());
                            if (result.success()) {
                                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                                        "message.create_aerofreight.admin_editor.publish_success",
                                        result.loadedFiles(), result.backup()), false);
                            } else {
                                net.minecraft.network.chat.Component message = cn.blockforge.generated.createareofreight.LocalizedMessages.hasKey(
                                        result.detail(), "message.create_aerofreight.validation.reload_rollback")
                                        ? cn.blockforge.generated.createareofreight.LocalizedMessages.component(result.detail())
                                        : net.minecraft.network.chat.Component.translatable(
                                        "message.create_aerofreight.admin_editor.publish_failure",
                                        cn.blockforge.generated.createareofreight.LocalizedMessages.component(result.detail()));
                                player.displayClientMessage(message.copy().withStyle(net.minecraft.ChatFormatting.RED), false);
                            }
                        }));
    }
}
