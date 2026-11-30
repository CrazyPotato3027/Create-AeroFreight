// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;
import java.util.function.Consumer;

/** A short-lived visual cue for the player who located an active order's loaded cargo. */
public record CargoLocateHighlightPayload(ResourceLocation dimension, UUID cargo, int color)
        implements CustomPacketPayload {
    public static final Type<CargoLocateHighlightPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "cargo_locate_highlight"));
    public static final StreamCodec<FriendlyByteBuf, CargoLocateHighlightPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, CargoLocateHighlightPayload::dimension,
            UUIDUtil.STREAM_CODEC, CargoLocateHighlightPayload::cargo,
            ByteBufCodecs.INT, CargoLocateHighlightPayload::color,
            CargoLocateHighlightPayload::new);

    private static Consumer<CargoLocateHighlightPayload> clientHandler = ignored -> {};

    public static void setClientHandler(Consumer<CargoLocateHighlightPayload> handler) {
        clientHandler = handler;
    }

    public static void dispatchClient(CargoLocateHighlightPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<CargoLocateHighlightPayload> type() {
        return TYPE;
    }
}
