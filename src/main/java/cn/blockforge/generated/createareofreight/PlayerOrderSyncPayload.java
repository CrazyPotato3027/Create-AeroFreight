// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

/** 玩家配送站订单页的实时订单列表和计时同步包。 */
public record PlayerOrderSyncPayload(int stationX, int stationY, int stationZ, int generationSeconds,
                                     boolean generate, net.minecraft.nbt.CompoundTag orders) implements CustomPacketPayload {
    public static final Type<PlayerOrderSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "player_order_sync"));
    public static final StreamCodec<io.netty.buffer.ByteBuf, PlayerOrderSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlayerOrderSyncPayload::stationX,
            ByteBufCodecs.VAR_INT, PlayerOrderSyncPayload::stationY,
            ByteBufCodecs.VAR_INT, PlayerOrderSyncPayload::stationZ,
            ByteBufCodecs.VAR_INT, PlayerOrderSyncPayload::generationSeconds,
            ByteBufCodecs.BOOL, PlayerOrderSyncPayload::generate,
            ByteBufCodecs.COMPOUND_TAG, PlayerOrderSyncPayload::orders,
            PlayerOrderSyncPayload::new);

    private static Consumer<PlayerOrderSyncPayload> clientHandler = ignored -> {};

    public PlayerOrderSyncPayload(net.minecraft.core.BlockPos stationPos, int generationSeconds, boolean generate,
                                  net.minecraft.nbt.CompoundTag orders) {
        this(stationPos.getX(), stationPos.getY(), stationPos.getZ(), generationSeconds, generate, orders);
    }

    public net.minecraft.core.BlockPos stationPos() {
        return new net.minecraft.core.BlockPos(stationX, stationY, stationZ);
    }

    public static void setClientHandler(Consumer<PlayerOrderSyncPayload> handler) {
        clientHandler = handler == null ? ignored -> {} : handler;
    }

    public static void dispatchClient(PlayerOrderSyncPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
