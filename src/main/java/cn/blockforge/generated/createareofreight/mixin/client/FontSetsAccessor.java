// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.mixin.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Function;

/** Reuse Minecraft's font resolver for the freight screens' scoped default font. */
@Mixin(Font.class)
public interface FontSetsAccessor {
    @Accessor("fonts")
    Function<ResourceLocation, FontSet> aerofreight$getFontSets();
}
