// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstonePackets.TypewriterKeys;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.screen.LinkedTypewriterScreen;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.screen.LinkedTypewriterMenuCommon;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class PrivateTypewriterScreen extends LinkedTypewriterScreen {
    public PrivateTypewriterScreen(LinkedTypewriterMenuCommon menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override public void sendNewKeys(boolean clear) {
        if (clear) getNewEntries().clearAll();
        PacketDistributor.sendToServer(new TypewriterKeys(getMenu().containerId, List.copyOf(getNewEntries().getEntries())));
    }

    @Override public void onClose() {
        if (modifier.psuedoEntry != null) modifier.psuedoEntry.finishModifications();
        sendNewKeys(false);
        if (minecraft.player != null) minecraft.player.closeContainer();
    }

    public void renderPrivateDevice(GuiGraphics graphics, int x, int y) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x + backgroundMain.width + 10, y + backgroundMain.height - 18, 100);
        pose.scale(2.5f, 2.5f, 1);
        graphics.renderItem(new ItemStack(PrivateRedstone.TYPEWRITER_ITEM.get()), 0, 0);
        pose.popPose();
    }
}
