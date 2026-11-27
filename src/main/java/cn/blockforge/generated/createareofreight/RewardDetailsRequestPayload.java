// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Bounded request for rewards of an order in the player's current menu. */
public record RewardDetailsRequestPayload(int containerId, int requestId, String orderId,
                                          long orderTime, long snapshotId, int offset) implements CustomPacketPayload {
    public static final Type<RewardDetailsRequestPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "reward_details_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RewardDetailsRequestPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, value) -> {
                buffer.writeVarInt(value.containerId); buffer.writeVarInt(value.requestId);
                buffer.writeUtf(value.orderId, 32); buffer.writeVarLong(value.orderTime);
                buffer.writeVarLong(value.snapshotId); buffer.writeVarInt(value.offset);
            }, buffer -> new RewardDetailsRequestPayload(buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readUtf(32), buffer.readVarLong(), buffer.readVarLong(), buffer.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
