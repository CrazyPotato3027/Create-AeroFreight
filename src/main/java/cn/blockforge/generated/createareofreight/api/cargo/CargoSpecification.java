// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.api.cargo;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * 一种可注册的货物物理规格。
 *
 * <p>方块使用 {@link Supplier} 延迟获取，兼容 NeoForge 的延迟注册。核心方块是货物结构原点实际
 * 放置的方块，外壳方块用于边界，其余旧核心仅用于识别已有存档中的兼容结构。
 */
public record CargoSpecification(ResourceLocation id, int width, int height, int length,
                                 Supplier<? extends Block> coreBlock,
                                 Supplier<? extends Block> shellBlock,
                                 boolean randomOrderEligible,
                                 boolean dockingCargo,
                                 List<Supplier<? extends Block>> compatibleCoreBlocks,
                                 int rewardUnitScale,
                                 int specialtyDrawCount) {
    /**
     * 保留这些字段供现有扩展源码兼容；自定义 NBT 货物不再使用固定尺寸上限。
     */
    public static final int MAX_WIDTH = Integer.MAX_VALUE;
    public static final int MAX_HEIGHT = Integer.MAX_VALUE;
    public static final int MAX_LENGTH = Integer.MAX_VALUE;

    public CargoSpecification {
        Objects.requireNonNull(id, "id");
        validateDimension("width", width);
        validateDimension("height", height);
        validateDimension("length", length);
        Objects.requireNonNull(coreBlock, "coreBlock");
        Objects.requireNonNull(shellBlock, "shellBlock");
        compatibleCoreBlocks = List.copyOf(Objects.requireNonNull(compatibleCoreBlocks, "compatibleCoreBlocks"));
        compatibleCoreBlocks.forEach(block -> Objects.requireNonNull(block, "compatibleCoreBlock"));
        if (rewardUnitScale < 1) throw new IllegalArgumentException("rewardUnitScale 必须大于零");
        if (specialtyDrawCount < 1) throw new IllegalArgumentException("specialtyDrawCount 必须大于零");
    }

    public CargoSpecification(ResourceLocation id, int width, int height, int length,
                              Supplier<? extends Block> coreBlock,
                              Supplier<? extends Block> shellBlock,
                              boolean randomOrderEligible) {
        this(id, width, height, length, coreBlock, shellBlock, randomOrderEligible, false, List.of());
    }

    public CargoSpecification(ResourceLocation id, int width, int height, int length,
                              Supplier<? extends Block> coreBlock,
                              Supplier<? extends Block> shellBlock,
                              boolean randomOrderEligible,
                              int rewardUnitScale,
                              int specialtyDrawCount) {
        this(id, width, height, length, coreBlock, shellBlock, randomOrderEligible, false, List.of(),
                rewardUnitScale, specialtyDrawCount);
    }

    public CargoSpecification(ResourceLocation id, int width, int height, int length,
                              Supplier<? extends Block> coreBlock,
                              Supplier<? extends Block> shellBlock,
                              boolean randomOrderEligible,
                              boolean dockingCargo,
                              List<Supplier<? extends Block>> compatibleCoreBlocks) {
        this(id, width, height, length, coreBlock, shellBlock, randomOrderEligible, dockingCargo,
                compatibleCoreBlocks,
                CargoRewardProfile.forDimensions(width, height, length).rewardUnitScale(),
                CargoRewardProfile.forDimensions(width, height, length).specialtyDrawCount());
    }

    public Block resolveCoreBlock() {
        return Objects.requireNonNull(coreBlock.get(), "coreBlock.get()");
    }

    public Block resolveShellBlock() {
        return Objects.requireNonNull(shellBlock.get(), "shellBlock.get()");
    }

    public boolean acceptsCore(Block block) {
        if (block == resolveCoreBlock()) return true;
        for (Supplier<? extends Block> compatible : compatibleCoreBlocks) {
            if (block == compatible.get()) return true;
        }
        return false;
    }

    public boolean recognizes(Block block) {
        return block == resolveShellBlock() || acceptsCore(block);
    }

    public int[] dimensions() {
        return new int[]{width, height, length};
    }

    private static void validateDimension(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " 必须大于零");
        }
    }
}
