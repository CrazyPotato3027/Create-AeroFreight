// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client.ui;

import cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;

import java.util.Objects;

/** One detached model per active screen, drawn with the GUI's orthographic projection. */
public final class AnimalOrderPreview {
    private static final float FRONT_YAW = 180.0F;
    private static final float VIEW_YAW = -45.0F;
    private static final float VIEW_ELEVATION = 30.0F;
    private ResourceLocation species;
    private ClientLevel level;
    private LivingEntity entity;
    private boolean adult;

    public static Component name(ResourceLocation id) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).<Component>map(type -> type.getDescription())
                .orElseGet(() -> Component.literal(id.toString()));
    }

    public static Component summary(AnimalOrderRequirement requirement) {
        return Component.translatable("screen.create_aerofreight.animal.requirement", name(requirement.species()), requirement.quantity());
    }

    public static Component summary(AnimalOrderRequirement requirement, Font font, int width) {
        Component full = summary(requirement);
        if (font.width(full) <= width) return full;
        String key = "screen.create_aerofreight.animal.requirement";
        int remaining = width - font.width(Component.translatable(key, "…", requirement.quantity()));
        String shortName = font.plainSubstrByWidth(name(requirement.species()).getString(), Math.max(0, remaining)) + "…";
        return Component.translatable(key, shortName, requirement.quantity());
    }

    public void render(GuiGraphics graphics, ResourceLocation id, boolean adultOnly, int x, int y, int width, int height) {
        Minecraft client = Minecraft.getInstance();
        if (level != client.level || !Objects.equals(id, species) || adultOnly != adult) {
            level = client.level;
            species = id;
            adult = adultOnly;
            entity = null;
            try {
                if (level != null && BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(type -> type.create(level))
                        .orElse(null) instanceof LivingEntity living) {
                    if (adultOnly && living instanceof AgeableMob ageable) ageable.setAge(0);
                    if (adultOnly && living instanceof Zombie zombie) zombie.setBaby(false);
                    // Match vanilla's front-facing inventory yaw at both ends of interpolation.
                    living.setYRot(FRONT_YAW);
                    living.setYBodyRot(FRONT_YAW);
                    living.setYHeadRot(FRONT_YAW);
                    living.yRotO = FRONT_YAW;
                    living.yBodyRotO = FRONT_YAW;
                    living.yHeadRotO = FRONT_YAW;
                    entity = living;
                }
            } catch (RuntimeException | LinkageError exception) {
                com.mojang.logging.LogUtils.getLogger().debug("Could not construct animal preview {}", id, exception);
            }
        }
        if (entity == null || width < 12 || height < 12) return;
        float extent = Math.max(0.25f, Math.max(entity.getBbHeight(), entity.getBbWidth() * 1.4f));
        float scale = Math.min(24, Math.min(width, height) * 0.75f / extent);
        var pose = graphics.pose();
        pose.pushPose();
        Lighting.setupForEntityInInventory();
        try {
            pose.translate(x + width / 2.0, y + height / 2.0, 60);
            pose.scale(scale, scale, -scale);
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            pose.mulPose(Axis.XP.rotationDegrees(-VIEW_ELEVATION));
            pose.mulPose(Axis.YP.rotationDegrees(VIEW_YAW));
            pose.translate(0, -entity.getBbHeight() / 2.0, 0);
            client.getEntityRenderDispatcher().getRenderer(entity).render(entity, FRONT_YAW, 0, pose, graphics.bufferSource(),
                    net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
            graphics.flush();
        } catch (RuntimeException | LinkageError exception) {
            entity = null;
            com.mojang.logging.LogUtils.getLogger().debug("Could not render animal preview {}", id, exception);
        } finally {
            pose.popPose();
            Lighting.setupFor3DItems();
        }
    }
}
