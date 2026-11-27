// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Consumer;

public record RewardDetailsPayload(int containerId, int requestId, CompoundTag data) implements CustomPacketPayload {
    public static final Type<RewardDetailsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "reward_details"));
    public static final StreamCodec<io.netty.buffer.ByteBuf, RewardDetailsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RewardDetailsPayload::containerId,
            ByteBufCodecs.VAR_INT, RewardDetailsPayload::requestId,
            ByteBufCodecs.COMPOUND_TAG, RewardDetailsPayload::data, RewardDetailsPayload::new);
    private static Consumer<RewardDetailsPayload> clientHandler = ignored -> {};
    public static void setClientHandler(Consumer<RewardDetailsPayload> handler) { clientHandler = handler; }
    public static void dispatchClient(RewardDetailsPayload value) { clientHandler.accept(value); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
