// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** The station instance is echoed back so an old click cannot like a replacement station. */
public record StationLikePayload(int containerId, BlockPos stationPos, UUID stationId) implements CustomPacketPayload {
    public static final Type<StationLikePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "station_like"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationLikePayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                buffer.writeBlockPos(payload.stationPos());
                buffer.writeUUID(payload.stationId());
            }, buffer -> new StationLikePayload(buffer.readVarInt(), buffer.readBlockPos(), buffer.readUUID()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
