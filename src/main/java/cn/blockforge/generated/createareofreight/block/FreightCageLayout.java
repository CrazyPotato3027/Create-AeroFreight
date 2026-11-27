// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/** Coordinates are measured from the bottom front-left cell so quarter turns preserve membership. */
public record FreightCageLayout(BlockPos anchor, Direction front, int width, int height) {
    private static final int[] FOOTPRINTS = {5, 3, 2, 1};
    private static final List<CageSize> REBUILD_SIZES = IntStream.of(FOOTPRINTS).boxed()
            .flatMap(width -> IntStream.rangeClosed(1, maxHeight(width)).mapToObj(height -> new CageSize(width, height)))
            .filter(size -> size.volume() > 1)
            .sorted(Comparator.comparingInt(CageSize::volume).thenComparingInt(CageSize::width).reversed())
            .toList();

    private record CageSize(int width, int height) {
        int volume() { return width * width * height; }
    }

    static int maxHeight(int width) {
        return switch (width) {
            case 1 -> 2;
            case 2 -> 3;
            case 3 -> 5;
            case 5 -> 8;
            default -> 0;
        };
    }

    public BlockPos at(int x, int y, int depth) {
        return anchor.relative(front.getClockWise(), x).above(y).relative(front.getOpposite(), depth);
    }

    public BlockPos door() {
        return at(width / 2, 0, 0);
    }

    public AABB bounds() {
        BlockPos far = at(width - 1, height - 1, width - 1);
        return new AABB(anchor).minmax(new AABB(far));
    }

    public static AABB entityBounds(Entity entity) {
        AABB bounds = entity.getBoundingBox();
        if (entity.isMultipartEntity() && entity.getParts() != null) {
            for (var part : entity.getParts()) if (part != null) bounds = bounds.minmax(part.getBoundingBox());
        }
        return bounds;
    }

    public Iterable<BlockPos> positions() {
        BlockPos far = at(width - 1, height - 1, width - 1);
        return BlockPos.betweenClosed(anchor, far);
    }

    @Nullable
    static FreightCageBlockEntity cageAt(Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof FreightCageBlockEntity cage ? cage : null;
    }

    @Nullable
    FreightCageBlockEntity root(Level level) {
        var root = cageAt(level, anchor);
        return root != null && equals(root.layout()) ? root : null;
    }

    boolean complete(Level level) {
        for (BlockPos pos : positions()) {
            var cell = cageAt(level, pos);
            if (cell == null || !equals(cell.layout())) return false;
        }
        return true;
    }

    /** A placement probes only the supported local footprints and loaded chunks. */
    static void assembleAround(ServerLevel level, BlockPos seed) {
        var cell = cageAt(level, seed);
        if (cell == null) return;
        var original = cell.layout();
        var body = Sable.HELPER.getContaining(level, seed);
        for (int width : FOOTPRINTS) {
            for (int dx = 0; dx < width; dx++) {
                for (int dz = 0; dz < width; dz++) {
                    int x = seed.getX() - dx;
                    int z = seed.getZ() - dz;
                    int seedY = seed.getY();
                    if (!isCageLayer(level, body, x, seedY, z, width)) continue;
                    int max = maxHeight(width);
                    int low = seedY;
                    int high = seedY;
                    while (seedY - low + 1 < max && isCageLayer(level, body, x, low-1, z, width)) low--;
                    while (high - seedY + 1 < max && isCageLayer(level, body, x, high+1, z, width)) high++;
                    int minHeight = width == 1 ? 2 : 1;
                    for (int height = Math.min(max, high-low+1); height >= minHeight; height--) {
                        for (int y = Math.max(low, seedY-height+1); y <= Math.min(seedY, high-height+1); y++) {
                            FreightCageLayout box = findMerge(level, x, y, z, width, height, original.front());
                            if (box != null) {
                                box.apply(level);
                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean isCageLayer(ServerLevel level, @Nullable SubLevel body, int x, int y, int z, int width) {
        if (level.isOutsideBuildHeight(y)) return false;
        for (BlockPos p : BlockPos.betweenClosed(x, y, z, x+width-1, y, z+width-1)) {
            if (cageAt(level, p) == null || Sable.HELPER.getContaining(level, p) != body) return false;
        }
        return true;
    }

    @Nullable
    private static FreightCageLayout findMerge(ServerLevel level, int x, int y, int z, int width, int height,
                                                Direction front) {
        int east = x+width-1;
        int south = z+width-1;
        AABB target = new AABB(x, y, z, east+1, y+height, south+1);
        int largest = 1;
        var checked = new HashSet<FreightCageLayout>();
        for (BlockPos p : BlockPos.betweenClosed(x, y, z, east, y+height-1, south)) {
            var cell = cageAt(level, p);
            if (cell == null) return null;
            var other = cell.layout();
            if (!checked.add(other)) continue;
            var root = other.root(level);
            if (root == null || root.occupied() || !target.equals(target.minmax(other.bounds()))) return null;
            int volume = other.width()*other.width()*other.height();
            if (volume > largest || (width == 1 && p.getY() == y)) {
                largest = volume;
                front = other.front();
            }
        }
        BlockPos corner = switch (front) {
            case NORTH -> new BlockPos(x, y, z);
            case EAST -> new BlockPos(east, y, z);
            case SOUTH -> new BlockPos(east, y, south);
            case WEST -> new BlockPos(x, y, south);
            default -> throw new IllegalArgumentException("Vertical cage front");
        };
        return new FreightCageLayout(corner, front, width, height);
    }

    private void apply(ServerLevel level) {
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                for (int z = 0; z < width; z++) {
                    var member = cageAt(level, at(x,y,z));
                    if (member == null) continue;
                    member.configure(this, x, y, z);
                }
            }
        }
    }

    /** Repartition only this cage. Each pass claims the largest complete volume still available. */
    void rebuildAfterRemoval(ServerLevel level, @Nullable BlockPos removed) {
        Set<BlockPos> available = new HashSet<>();
        for (BlockPos pos : positions()) {
            if (pos.equals(removed)) continue;
            var member = cageAt(level, pos);
            if (member != null && equals(member.layout())) {
                if (member.occupied()) {
                    // A forced edit can split an occupied cage. Keep the occupant at its saved cell.
                    member.configure(new FreightCageLayout(pos.immutable(), front, 1, 1), 0, 0, 0);
                } else {
                    available.add(pos.immutable());
                }
            }
        }
        for (CageSize size : REBUILD_SIZES) {
            if (size.volume() > available.size()) continue;
            for (int y = 0; y <= height - size.height(); y++) {
                for (int x = 0; x <= width - size.width(); x++) {
                    for (int z = 0; z <= width - size.width(); z++) {
                        var box = new FreightCageLayout(at(x, y, z), front, size.width(), size.height());
                        if (box.fitsIn(available)) {
                            box.apply(level);
                            box.positions().forEach(available::remove);
                        }
                    }
                }
            }
        }
        for (BlockPos pos : available) {
            var member = cageAt(level, pos);
            if (member != null) member.configure(new FreightCageLayout(pos, front, 1, 1), 0, 0, 0);
        }
    }

    private boolean fitsIn(Set<BlockPos> available) {
        for (BlockPos pos : positions()) {
            if (!available.contains(pos)) return false;
        }
        return true;
    }

    static List<BlockPos> additionalBlocks(Level level, BlockPos pos, Set<BlockPos> visited) {
        var member = cageAt(level, pos);
        if (member == null) return List.of();
        var box = member.layout();
        var result = new ArrayList<BlockPos>();
        for (BlockPos p : box.positions()) {
            if (visited.contains(p)) continue;
            var other = cageAt(level, p);
            if (other != null && box.equals(other.layout())) result.add(p.immutable());
        }
        return result;
    }
}
