// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 玩家配送站公告修改请求；服务器会重新校验菜单、权限、长度和违禁词。 */
public record PlayerStationAnnouncementPayload(int stationX, int stationY, int stationZ, String announcement,
                                               boolean showLikes, boolean showDeliveries)
        implements CustomPacketPayload {
    public static final Type<PlayerStationAnnouncementPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "player_station_announcement"));
    public static final StreamCodec<ByteBuf, PlayerStationAnnouncementPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlayerStationAnnouncementPayload::stationX,
            ByteBufCodecs.VAR_INT, PlayerStationAnnouncementPayload::stationY,
            ByteBufCodecs.VAR_INT, PlayerStationAnnouncementPayload::stationZ,
            ByteBufCodecs.stringUtf8(1_200), PlayerStationAnnouncementPayload::announcement,
            ByteBufCodecs.BOOL, PlayerStationAnnouncementPayload::showLikes,
            ByteBufCodecs.BOOL, PlayerStationAnnouncementPayload::showDeliveries,
            PlayerStationAnnouncementPayload::new);

    public PlayerStationAnnouncementPayload(int x, int y, int z, String announcement) {
        this(x, y, z, announcement, false, false);
    }

    public net.minecraft.core.BlockPos stationPos() {
        return new net.minecraft.core.BlockPos(stationX, stationY, stationZ);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
