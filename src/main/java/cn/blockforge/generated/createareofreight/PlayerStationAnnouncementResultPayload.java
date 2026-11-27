// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

/** 公告保存结果，用于在平台管理界面弹出明确的失败原因。 */
public record PlayerStationAnnouncementResultPayload(boolean success, String message,
                                                     String announcement) implements CustomPacketPayload {
    public static final Type<PlayerStationAnnouncementResultPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "player_station_announcement_result"));
    public static final StreamCodec<ByteBuf, PlayerStationAnnouncementResultPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PlayerStationAnnouncementResultPayload::success,
            ByteBufCodecs.stringUtf8(16_384), PlayerStationAnnouncementResultPayload::message,
            ByteBufCodecs.stringUtf8(1_200), PlayerStationAnnouncementResultPayload::announcement,
            PlayerStationAnnouncementResultPayload::new);

    private static Consumer<PlayerStationAnnouncementResultPayload> clientHandler = ignored -> { };

    public static void setClientHandler(Consumer<PlayerStationAnnouncementResultPayload> handler) {
        clientHandler = handler == null ? ignored -> { } : handler;
    }

    public static void dispatchClient(PlayerStationAnnouncementResultPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
