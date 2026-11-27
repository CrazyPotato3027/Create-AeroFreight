// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 平台编组名称修改请求；服务端会重新验证玩家所有权和组编号。 */
public record PlatformGroupPayload(int stationX, int stationY, int stationZ, int groupId, String name)
        implements CustomPacketPayload {
    public static final Type<PlatformGroupPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "platform_group"));
    public static final StreamCodec<ByteBuf, PlatformGroupPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlatformGroupPayload::stationX,
            ByteBufCodecs.VAR_INT, PlatformGroupPayload::stationY,
            ByteBufCodecs.VAR_INT, PlatformGroupPayload::stationZ,
            ByteBufCodecs.VAR_INT, PlatformGroupPayload::groupId,
            ByteBufCodecs.stringUtf8(24), PlatformGroupPayload::name,
            PlatformGroupPayload::new);

    public net.minecraft.core.BlockPos stationPos() {
        return new net.minecraft.core.BlockPos(stationX, stationY, stationZ);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
