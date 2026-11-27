// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

/** 玩家配送站平台管理界面的服务端数据刷新包。 */
public record PlayerPlatformSyncPayload(int stationX, int stationY, int stationZ,
                                        net.minecraft.nbt.CompoundTag snapshot)
        implements CustomPacketPayload {
    public static final Type<PlayerPlatformSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "player_platform_sync"));
    public static final StreamCodec<io.netty.buffer.ByteBuf, PlayerPlatformSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, PlayerPlatformSyncPayload::stationX,
                    ByteBufCodecs.VAR_INT, PlayerPlatformSyncPayload::stationY,
                    ByteBufCodecs.VAR_INT, PlayerPlatformSyncPayload::stationZ,
                    ByteBufCodecs.COMPOUND_TAG, PlayerPlatformSyncPayload::snapshot,
                    PlayerPlatformSyncPayload::new);

    private static Consumer<PlayerPlatformSyncPayload> clientHandler = ignored -> {};

    public PlayerPlatformSyncPayload(net.minecraft.core.BlockPos stationPos, net.minecraft.nbt.CompoundTag snapshot) {
        this(stationPos.getX(), stationPos.getY(), stationPos.getZ(), snapshot);
    }

    public net.minecraft.core.BlockPos stationPos() {
        return new net.minecraft.core.BlockPos(stationX, stationY, stationZ);
    }

    public static void setClientHandler(Consumer<PlayerPlatformSyncPayload> handler) {
        clientHandler = handler == null ? ignored -> {} : handler;
    }

    public static void dispatchClient(PlayerPlatformSyncPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
