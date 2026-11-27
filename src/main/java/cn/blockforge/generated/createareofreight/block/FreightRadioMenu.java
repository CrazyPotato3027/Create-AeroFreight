// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioNetwork;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioRuntime;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class FreightRadioMenu extends AbstractContainerMenu {
    @Nullable private final FreightRadioBlockEntity radio;
    private final boolean transmitter;
    private final String initialMessage;
    private final int initialRange;

    public FreightRadioMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, null, buffer.readBoolean(), buffer.readUtf(FreightRadioNetwork.MAX_TEXT_UNITS), buffer.readVarInt());
    }

    FreightRadioMenu(int id, FreightRadioBlockEntity radio) {
        this(id, radio, radio.isTransmitter(), "", radio.range());
    }

    private FreightRadioMenu(int id, @Nullable FreightRadioBlockEntity radio, boolean transmitter, String message, int range) {
        super(GeneratedMod.FREIGHT_RADIO_MENU.get(), id);
        this.radio = radio;
        this.transmitter = transmitter;
        this.initialMessage = message;
        this.initialRange = range;
    }

    public boolean transmitter() { return transmitter; }
    public String initialMessage() { return initialMessage; }
    public int initialRange() { return initialRange; }
    public @Nullable FreightRadioBlockEntity radio() { return radio; }

    @Override
    public boolean stillValid(Player player) {
        if (radio == null) return player.level().isClientSide;
        return player.level() instanceof ServerLevel level && level == radio.getLevel() && !radio.isRemoved()
                && radio.canConfigure(player)
                && player.position().distanceToSqr(radio.worldCenter()) <= 64
                && FreightRadioRuntime.loadedEntity(level, radio.getBlockPos()) == radio;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
