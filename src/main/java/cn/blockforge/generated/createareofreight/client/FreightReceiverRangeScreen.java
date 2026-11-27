// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.block.FreightRadioBlockEntity;
import cn.blockforge.generated.createareofreight.block.FreightRadioMenu;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightRadioNetwork;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class FreightReceiverRangeScreen extends HeldValueSettingsScreen<FreightRadioMenu> {
    private static final String PREFIX = "screen.create_aerofreight.radio.";

    public FreightReceiverRangeScreen(FreightRadioMenu menu) {
        super(menu, Component.translatable(PREFIX + "range"), Component.translatable(PREFIX + "range_unit"),
                1, FreightRadioBlockEntity.MAX_RANGE, menu.initialRange());
    }

    @Override
    protected void commit(int value) {
        PacketDistributor.sendToServer(new FreightRadioNetwork.Edit(menu.containerId, "", value));
    }
}
