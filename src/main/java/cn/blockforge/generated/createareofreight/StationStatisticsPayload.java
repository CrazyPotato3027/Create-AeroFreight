// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

/** A small live snapshot, separate from generated orders and their fixed introduction text. */
public record StationStatisticsPayload(int containerId, CompoundTag snapshot) implements CustomPacketPayload {
    public static final Type<StationStatisticsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "station_statistics"));
    public static final StreamCodec<ByteBuf, StationStatisticsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StationStatisticsPayload::containerId,
            ByteBufCodecs.COMPOUND_TAG, StationStatisticsPayload::snapshot, StationStatisticsPayload::new);
    private static Consumer<StationStatisticsPayload> clientHandler = ignored -> {};

    public static void setClientHandler(Consumer<StationStatisticsPayload> handler) { clientHandler = handler; }
    public static void dispatchClient(StationStatisticsPayload payload) { clientHandler.accept(payload); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
