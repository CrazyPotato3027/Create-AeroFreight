// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 客户端提交订单编辑器草稿；服务端重新校验全部内容后才写入配置。 */
public record AdminOrderEditorPublishPayload(CompoundTag snapshot) implements CustomPacketPayload {
    public static final Type<AdminOrderEditorPublishPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "admin_order_editor_publish"));
    public static final StreamCodec<ByteBuf, AdminOrderEditorPublishPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.COMPOUND_TAG, AdminOrderEditorPublishPayload::snapshot,
            AdminOrderEditorPublishPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
