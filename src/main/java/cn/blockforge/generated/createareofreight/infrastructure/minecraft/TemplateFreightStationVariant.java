// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import cn.blockforge.generated.createareofreight.FreightStationLayout;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.api.station.StationStructureVariant;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import org.slf4j.Logger;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/** 从数据包结构模板放置站点，并在资源不可用时回退到内置布局。 */
public final class TemplateFreightStationVariant implements StationStructureVariant {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation DEFAULT_TEMPLATE_ID = ResourceLocation.fromNamespaceAndPath(
            GeneratedMod.MOD_ID, "freight_station/default");

    private final ResourceLocation variantId;
    private final ResourceLocation templateId;
    private final int selectionWeight;
    private final EmbeddedFreightStationVariant fallback = new EmbeddedFreightStationVariant();
    private final AtomicBoolean fallbackReported = new AtomicBoolean();

    public TemplateFreightStationVariant() {
        this(EmbeddedFreightStationVariant.ID, DEFAULT_TEMPLATE_ID, 1);
    }

    public TemplateFreightStationVariant(ResourceLocation variantId, ResourceLocation templateId,
                                         int selectionWeight) {
        this.variantId = Objects.requireNonNull(variantId, "variantId");
        this.templateId = Objects.requireNonNull(templateId, "templateId");
        if (selectionWeight <= 0) {
            throw new IllegalArgumentException("配送站布局权重必须大于零: " + selectionWeight);
        }
        this.selectionWeight = selectionWeight;
    }

    @Override
    public ResourceLocation id() {
        return variantId;
    }

    @Override
    public int selectionWeight() {
        return selectionWeight;
    }

    @Override
    public void place(WorldGenLevel level, BlockPos anchor, BoundingBox chunkBox, int flags, RandomSource random) {
        var template = level.getLevel().getStructureManager().get(templateId);
        if (template.isEmpty()) {
            useFallback(level, anchor, chunkBox, flags, random, "结构资源不存在");
            return;
        }
        var size = template.get().getSize();
        int expectedX = FreightStationLayout.MAX_X_OFFSET - FreightStationLayout.MIN_X_OFFSET + 1;
        int expectedY = FreightStationLayout.MAX_Y_OFFSET - FreightStationLayout.MIN_Y_OFFSET + 1;
        int expectedZ = FreightStationLayout.MAX_Z_OFFSET - FreightStationLayout.MIN_Z_OFFSET + 1;
        if (size.getX() != expectedX || size.getY() != expectedY || size.getZ() != expectedZ) {
            useFallback(level, anchor, chunkBox, flags, random,
                    "结构尺寸应为 " + expectedX + "x" + expectedY + "x" + expectedZ + "，实际为 "
                            + size.getX() + "x" + size.getY() + "x" + size.getZ());
            return;
        }

        BlockPos origin = anchor.offset(FreightStationLayout.MIN_X_OFFSET,
                FreightStationLayout.MIN_Y_OFFSET, FreightStationLayout.MIN_Z_OFFSET);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setBoundingBox(chunkBox)
                .setIgnoreEntities(true)
                .setKnownShape(true)
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        if (!template.get().placeInWorld(level, origin, origin, settings, random, flags)) {
            useFallback(level, anchor, chunkBox, flags, random, "结构资源没有可放置内容");
        }
    }

    private void useFallback(WorldGenLevel level, BlockPos anchor, BoundingBox chunkBox, int flags,
                             RandomSource random, String reason) {
        if (fallbackReported.compareAndSet(false, true)) {
            LOGGER.error("无法使用配送站结构模板 {}：{}；已回退到内置布局", templateId, reason);
        }
        fallback.place(level, anchor, chunkBox, flags, random);
    }
}
