// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.network;

import net.minecraft.network.FriendlyByteBuf;

/** Explicit header for order snapshots exchanged by menus and payloads. */
public final class OrderNetworkProtocol {
    public static final int CURRENT = 7;

    private OrderNetworkProtocol() {
    }

    public static void writeHeader(FriendlyByteBuf buffer) {
        buffer.writeVarInt(CURRENT);
    }

    public static void readHeader(FriendlyByteBuf buffer) {
        int version = buffer.readVarInt();
        if (version != CURRENT) {
            throw new IllegalStateException("Unsupported freight order network version: " + version);
        }
    }
}
