// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/** 随物品保存的货运目标；绑定 UUID 用于让卸载容器中的旧指南针也能可靠失效。 */
public record FreightCompassTarget(UUID bindingId, UUID owner, String orderId, GlobalPos destination) {
    public static final Codec<FreightCompassTarget> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("binding_id").forGetter(FreightCompassTarget::bindingId),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(FreightCompassTarget::owner),
            Codec.STRING.fieldOf("order_id").forGetter(FreightCompassTarget::orderId),
            GlobalPos.CODEC.fieldOf("destination").forGetter(FreightCompassTarget::destination)
    ).apply(instance, FreightCompassTarget::new));

    public static final StreamCodec<ByteBuf, FreightCompassTarget> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FreightCompassTarget::bindingId,
            UUIDUtil.STREAM_CODEC, FreightCompassTarget::owner,
            ByteBufCodecs.stringUtf8(32), FreightCompassTarget::orderId,
            GlobalPos.STREAM_CODEC, FreightCompassTarget::destination,
            FreightCompassTarget::new);
}
