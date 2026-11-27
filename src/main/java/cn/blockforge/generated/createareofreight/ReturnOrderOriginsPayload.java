// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.infrastructure.network.ReturnOrderOrigins;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

/** Refreshes display-only origins for one open station menu, never another player's orders. */
public record ReturnOrderOriginsPayload(int containerId, BlockPos stationPos, ReturnOrderOrigins origins)
        implements CustomPacketPayload {
    public static final Type<ReturnOrderOriginsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "return_order_origins"));
    public static final StreamCodec<FriendlyByteBuf, ReturnOrderOriginsPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                buffer.writeBlockPos(payload.stationPos());
                payload.origins().write(buffer);
            }, buffer -> new ReturnOrderOriginsPayload(buffer.readVarInt(), buffer.readBlockPos(),
                    ReturnOrderOrigins.read(buffer)));
    private static Consumer<ReturnOrderOriginsPayload> clientHandler = ignored -> {};

    public static void setClientHandler(Consumer<ReturnOrderOriginsPayload> handler) {
        clientHandler = handler == null ? ignored -> {} : handler;
    }

    public static void dispatchClient(ReturnOrderOriginsPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
