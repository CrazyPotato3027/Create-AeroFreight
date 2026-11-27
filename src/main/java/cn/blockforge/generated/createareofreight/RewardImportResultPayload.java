// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.function.Consumer;

public record RewardImportResultPayload(int containerId, CompoundTag result) implements CustomPacketPayload {
    public static final Type<RewardImportResultPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "reward_import_result"));
    public static final StreamCodec<io.netty.buffer.ByteBuf, RewardImportResultPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RewardImportResultPayload::containerId,
            ByteBufCodecs.COMPOUND_TAG, RewardImportResultPayload::result, RewardImportResultPayload::new);
    private static Consumer<RewardImportResultPayload> clientHandler = ignored -> {};
    public static void setClientHandler(Consumer<RewardImportResultPayload> handler) { clientHandler = handler; }
    public static void dispatchClient(RewardImportResultPayload payload) { clientHandler.accept(payload); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
