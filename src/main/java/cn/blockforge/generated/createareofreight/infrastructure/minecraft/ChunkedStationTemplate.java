// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;

import java.util.*;

/** Immutable local block index, with a bounded cache of ordinary vanilla templates for each clip. */
public final class ChunkedStationTemplate {
    private record Indexed(int order, BlockPos position, CompoundTag tag) {}
    private record Clip(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}
    private record Slice(StructureTemplate template, long weight) {}
    private final CompoundTag header = new CompoundTag();
    private final Map<Long, List<Indexed>> tiles = new HashMap<>();
    private final LinkedHashMap<Clip, Slice> slices = new LinkedHashMap<>(16, .75f, true);
    private final HolderGetter<Block> blocks;
    private final StructureTemplate smallTemplate;
    private final int width, height, length, paletteCount;
    private final long blockBudget;
    private long cachedWeight;

    /** The caller owns the prepared root and must not mutate it after publication. */
    public ChunkedStationTemplate(CompoundTag root, HolderGetter<Block> blocks) {
        this.blocks = blocks;
        ListTag size = root.getList("size", Tag.TAG_INT);
        width = size.getInt(0); height = size.getInt(1); length = size.getInt(2);
        for (String key : List.of("size", "palette", "palettes", "DataVersion", "author")) {
            Tag value = root.get(key);
            if (value != null) header.put(key, value.copy());
        }
        paletteCount = Math.max(1, root.getList("palettes", Tag.TAG_LIST).size());
        ListTag entries = root.getList("blocks", Tag.TAG_COMPOUND);
        // Bound retained slices by records as well as entry count: a large template must not
        // multiply into an unlimited collection of all 256 possible origin alignments.
        blockBudget = Math.max(256L, (long) entries.size() * paletteCount);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag tag = entries.getCompound(i); ListTag pos = tag.getList("pos", Tag.TAG_INT);
            BlockPos point = new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
            tiles.computeIfAbsent(tile(point.getX() >> 4, point.getZ() >> 4), ignored -> new ArrayList<>())
                    .add(new Indexed(i, point, tag));
        }
        // Validate all palettes once, under the owning cache entry's merged load. This also
        // supplies the fast path for whole-template placements without retaining an extra copy.
        StructureTemplate complete = new StructureTemplate(); complete.load(blocks, root);
        // The built-in station has only 197 records. Parsing and caching many tiny slices would
        // cost more than filtering that small list, so keep vanilla's cheap path for small NBTs.
        smallTemplate = entries.size() <= 512 ? complete : null;
        if (smallTemplate != null) tiles.clear();
        cachedWeight = (long) entries.size() * paletteCount;
        slices.put(new Clip(0, 0, 0, width - 1, height - 1, length - 1), new Slice(complete, cachedWeight));
    }

    public boolean place(WorldGenLevel level, BlockPos origin, BoundingBox box, int flags, RandomSource random) {
        if (smallTemplate != null) return placeTemplate(smallTemplate, level, origin, box, flags, random);
        Clip clip = new Clip(min(box.minX(), origin.getX(), width), min(box.minY(), origin.getY(), height),
                min(box.minZ(), origin.getZ(), length), max(box.maxX(), origin.getX(), width),
                max(box.maxY(), origin.getY(), height), max(box.maxZ(), origin.getZ(), length));
        if (clip.minX > clip.maxX || clip.minY > clip.maxY || clip.minZ > clip.maxZ) return true;
        Slice slice = slice(clip);
        // The full template is nonempty, but this chunk may only contain its foundation/headroom.
        if (slice.weight == 0) return true;
        return placeTemplate(slice.template, level, origin, box, flags, random);
    }

    private static boolean placeTemplate(StructureTemplate template, WorldGenLevel level, BlockPos origin,
                                         BoundingBox box, int flags, RandomSource random) {
        var settings = new StructurePlaceSettings().setBoundingBox(box).setIgnoreEntities(true)
                .setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        return template.placeInWorld(level, origin, origin, settings, random, flags);
    }

    private synchronized Slice slice(Clip clip) {
        Slice cached = slices.get(clip);
        if (cached != null) return cached;
        List<Indexed> selected = new ArrayList<>();
        for (int x = clip.minX >> 4; x <= clip.maxX >> 4; x++) {
            for (int z = clip.minZ >> 4; z <= clip.maxZ >> 4; z++) {
                for (Indexed entry : tiles.getOrDefault(tile(x, z), List.of())) {
                    BlockPos p = entry.position;
                    if (p.getX() >= clip.minX && p.getX() <= clip.maxX && p.getY() >= clip.minY
                            && p.getY() <= clip.maxY && p.getZ() >= clip.minZ && p.getZ() <= clip.maxZ) selected.add(entry);
                }
            }
        }
        // Vanilla load sorts placement categories; retaining original order also preserves ties.
        selected.sort(Comparator.comparingInt(Indexed::order));
        StructureTemplate template = null;
        if (!selected.isEmpty()) {
            CompoundTag root = header.copy(); ListTag entries = new ListTag();
            selected.forEach(entry -> entries.add(entry.tag)); root.put("blocks", entries);
            template = new StructureTemplate(); template.load(blocks, root);
        }
        Slice result = new Slice(template, (long) selected.size() * paletteCount);
        slices.put(clip, result); cachedWeight += result.weight;
        var iterator = slices.entrySet().iterator();
        while ((cachedWeight > blockBudget || slices.size() > 128) && iterator.hasNext()) {
            cachedWeight -= iterator.next().getValue().weight; iterator.remove();
        }
        return result;
    }

    private static long tile(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }
    private static int min(int world, int origin, int size) { return (int) Math.min(size, Math.max(0L, (long) world - origin)); }
    private static int max(int world, int origin, int size) { return (int) Math.max(-1L, Math.min(size - 1L, (long) world - origin)); }
}
