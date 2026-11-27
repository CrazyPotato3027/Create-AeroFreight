// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Administrator preset operations; import always reads the authenticated server-side main hand. */
public record RewardImportRequestPayload(int containerId, net.minecraft.nbt.CompoundTag request) implements CustomPacketPayload {
    public static final Type<RewardImportRequestPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "reward_import_request"));
    public static final StreamCodec<io.netty.buffer.ByteBuf, RewardImportRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RewardImportRequestPayload::containerId,
            ByteBufCodecs.COMPOUND_TAG, RewardImportRequestPayload::request, RewardImportRequestPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
