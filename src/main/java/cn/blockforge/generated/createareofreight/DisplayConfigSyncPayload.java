// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 仅包含客户端展示需要的数据，不把配置对象或服务端配置状态共享给客户端。 */
public record DisplayConfigSyncPayload(CompoundTag snapshot) implements CustomPacketPayload {
    public static final Type<DisplayConfigSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "display_config_sync"));
    public static final StreamCodec<io.netty.buffer.ByteBuf, DisplayConfigSyncPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, DisplayConfigSyncPayload::snapshot,
                    DisplayConfigSyncPayload::new);
    private static Consumer<DisplayConfigSyncPayload> clientHandler = ignored -> {};

    public static void setClientHandler(Consumer<DisplayConfigSyncPayload> handler) {
        clientHandler = handler;
    }

    public static void dispatchClient(DisplayConfigSyncPayload payload) {
        clientHandler.accept(payload);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
