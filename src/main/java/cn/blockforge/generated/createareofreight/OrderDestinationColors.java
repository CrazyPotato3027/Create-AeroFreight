// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 为订单目的地提供跨界面稳定且互不冲突的边框颜色。 */
public final class OrderDestinationColors {
    public static final List<Swatch> SWATCHES = List.of(
            new Swatch("red", 0xFFE05A5A),
            new Swatch("orange", 0xFFE89245),
            new Swatch("yellow", 0xFFE5C84B),
            new Swatch("green", 0xFF62B96B),
            new Swatch("cyan", 0xFF45BFC0),
            new Swatch("blue", 0xFF5B8FE8),
            new Swatch("purple", 0xFFAE72D1),
            new Swatch("white", 0xFFFFFFFF));

    public record Swatch(String name, int color) {}

    private OrderDestinationColors() {
    }

    /**
     * 为当前界面中的目的地分配颜色。先按坐标排序，再从目的地哈希对应的颜色开始顺延，
     * 因此相同目的地在不同界面中保持一致，而当前列表中的不同目的地不会意外使用同色边框。
     */
    public static Map<BlockPos, Integer> forDestinations(Iterable<BlockPos> destinations) {
        Set<BlockPos> unique = new HashSet<>();
        for (BlockPos destination : destinations) {
            if (destination != null) unique.add(destination.immutable());
        }
        List<BlockPos> ordered = new ArrayList<>(unique);
        ordered.sort(Comparator.comparingInt((BlockPos position) -> position.getX())
                .thenComparingInt(position -> position.getY())
                .thenComparingInt(position -> position.getZ()));

        Map<BlockPos, Integer> colors = new LinkedHashMap<>();
        Set<Integer> usedColors = new HashSet<>();
        for (BlockPos destination : ordered) {
            int preferred = preferredIndex(destination);
            int selected = preferred;
            for (int offset = 0; offset < SWATCHES.size(); offset++) {
                int candidate = Math.floorMod(preferred + offset, SWATCHES.size());
                if (!usedColors.contains(candidate)) {
                    selected = candidate;
                    break;
                }
            }
            colors.put(destination, SWATCHES.get(selected).color());
            usedColors.add(selected);
        }
        return colors;
    }

    /** 兼容只需要单个目的地的调用；多目的地界面应使用 {@link #forDestinations(Iterable)}。 */
    public static int borderColor(BlockPos destination) {
        return SWATCHES.get(preferredIndex(destination)).color();
    }

    private static int preferredIndex(BlockPos destination) {
        int hash = destination.getX() * 73428767
                ^ destination.getY() * 912931
                ^ destination.getZ() * 19349663;
        return Math.floorMod(hash, SWATCHES.size());
    }
}
