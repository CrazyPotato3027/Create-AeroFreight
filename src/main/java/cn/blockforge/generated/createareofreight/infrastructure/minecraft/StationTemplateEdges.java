// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;
import java.util.*;

/** Rebuilds per-position platform states in memory, preserving every palette and all block NBT. */
public final class StationTemplateEdges {
    private StationTemplateEdges() {}
    public record Prepared(CompoundTag root, List<BlockPos> boundaryChecks) {}

    public static Prepared prepare(CompoundTag original) {
        CompoundTag root = original.copy();
        List<ListTag> palettes = new ArrayList<>();
        if (root.contains("palettes", Tag.TAG_LIST)) {
            ListTag all = root.getList("palettes", Tag.TAG_LIST);
            for (int i = 0; i < all.size(); i++) palettes.add(all.getList(i));
        } else palettes.add(root.getList("palette", Tag.TAG_COMPOUND));
        if (palettes.isEmpty()) return new Prepared(root, List.of());
        ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
        Map<BlockPos, Integer> states = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i); ListTag pos = block.getList("pos", Tag.TAG_INT);
            states.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), block.getInt("state"));
        }
        List<Set<BlockPos>> platforms = new ArrayList<>();
        for (ListTag palette : palettes) {
            Set<BlockPos> positions = new HashSet<>();
            states.forEach((pos, index) -> {
                if (index < 0 || index >= palette.size()) throw new IllegalArgumentException("Invalid station palette index");
                if (platform(palette.getCompound(index))) positions.add(pos);
            });
            platforms.add(positions);
        }
        Set<BlockPos> boundary = new LinkedHashSet<>();
        List<ListTag> rebuilt = palettes.stream().map(ignored -> new ListTag()).toList();
        Map<List<CompoundTag>, Integer> indices = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i); ListTag coords = block.getList("pos", Tag.TAG_INT);
            BlockPos pos = new BlockPos(coords.getInt(0), coords.getInt(1), coords.getInt(2));
            int oldIndex = block.getInt("state");
            List<CompoundTag> variants = new ArrayList<>();
            for (int p = 0; p < palettes.size(); p++) {
                CompoundTag state = palettes.get(p).getCompound(oldIndex).copy();
                if (platform(state)) {
                    CompoundTag properties = state.getCompound("Properties").copy();
                    for (Direction direction : Direction.Plane.HORIZONTAL) {
                        BlockPos neighbour = pos.relative(direction);
                        properties.putString(direction.getName(), Boolean.toString(!platforms.get(p).contains(neighbour)));
                        Integer neighbourIndex = states.get(neighbour);
                        if (neighbourIndex == null || palettes.get(p).getCompound(neighbourIndex).getString("Name").equals("minecraft:structure_void")) {
                            boundary.add(pos); boundary.add(neighbour);
                        }
                    }
                    state.put("Properties", properties);
                }
                variants.add(state);
            }
            Integer index = indices.get(variants);
            if (index == null) {
                index = indices.size(); indices.put(variants, index);
                for (int p = 0; p < variants.size(); p++) rebuilt.get(p).add(variants.get(p));
            }
            block.putInt("state", index);
        }
        if (root.contains("palettes", Tag.TAG_LIST)) {
            ListTag all = new ListTag(); rebuilt.forEach(all::add); root.put("palettes", all);
        } else root.put("palette", rebuilt.getFirst());
        return new Prepared(root, List.copyOf(boundary));
    }
    private static boolean platform(CompoundTag state) {
        return "create_aerofreight:freight_platform".equals(NamespaceMigration.canonicalId(state.getString("Name")));
    }
}
