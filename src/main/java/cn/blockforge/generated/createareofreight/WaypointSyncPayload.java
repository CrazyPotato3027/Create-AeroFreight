// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

/** 可选 Xaero 联动：同步当前订单目的地集合；没有 Xaero 时客户端直接忽略。 */
public record WaypointSyncPayload(net.minecraft.nbt.CompoundTag destinations) implements CustomPacketPayload {
    public static final Type<WaypointSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "waypoint_sync"));
    public static final StreamCodec<io.netty.buffer.ByteBuf, WaypointSyncPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, WaypointSyncPayload::destinations,
                    WaypointSyncPayload::new);
    private static Consumer<WaypointSyncPayload> clientHandler = ignored -> {};

    public static void setClientHandler(Consumer<WaypointSyncPayload> handler) {
        clientHandler = handler == null ? ignored -> {} : handler;
    }

    public static void dispatchClient(WaypointSyncPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
