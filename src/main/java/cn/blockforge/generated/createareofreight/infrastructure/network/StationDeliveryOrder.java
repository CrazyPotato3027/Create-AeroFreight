// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.network;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

/** The identity of a delivery displayed by a single open station menu. */
public record StationDeliveryOrder(UUID carrier, String id, long acceptedAt, BlockPos source, String cargoUuid) {
    public static StationDeliveryOrder of(UUID carrier, ActiveFreightOrder order) {
        return new StationDeliveryOrder(carrier, order.id(), order.acceptedAt(), order.sourceStation(), order.cargoSublevelUuid());
    }

    public boolean matches(ActiveFreightOrder order) {
        return id.equals(order.id()) && acceptedAt == order.acceptedAt()
                && source.equals(order.sourceStation()) && cargoUuid.equals(order.cargoSublevelUuid());
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeUUID(carrier);
        buffer.writeUtf(id, 32);
        buffer.writeVarLong(acceptedAt);
        buffer.writeBlockPos(source);
        buffer.writeUtf(cargoUuid, 40);
    }

    public static StationDeliveryOrder read(FriendlyByteBuf buffer) {
        return new StationDeliveryOrder(buffer.readUUID(), buffer.readUtf(32), buffer.readVarLong(),
                buffer.readBlockPos(), buffer.readUtf(40));
    }
}
