// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 货运清单请求为指定进行中订单创建一个 Xaero 路径点。 */
public record WaypointRequestPayload(String orderId) implements CustomPacketPayload {
    public static final Type<WaypointRequestPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "waypoint_request"));
    public static final StreamCodec<ByteBuf, WaypointRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), WaypointRequestPayload::orderId, WaypointRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
