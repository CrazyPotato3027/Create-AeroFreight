// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Registers the freight headset models before NeoForge bakes standalone models. */
@EventBusSubscriber(modid = GeneratedMod.MOD_ID, value = Dist.CLIENT)
public final class BlazeBurnerFreightModelEvents {
    private BlazeBurnerFreightModelEvents() {
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        // PartialModel entries must exist before Flywheel's own handler collects them.
        BlazeBurnerFreightVisual.initializeModels();
        event.register(ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "block/freight_headset_blue")));
        event.register(ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "block/freight_headset_black")));
    }
}
