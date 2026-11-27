// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.cargo;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.CargoAssembly;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 当前 Sable 物理货柜的运行时查询与生命周期操作。
 *
 * <p>订单和站点只通过这个边界访问物理货柜，不再回退扫描旧版静态方块阵列。</p>
 */
public final class PhysicalCargoService {
    public static final PhysicalCargoService INSTANCE = new PhysicalCargoService();
    public static final String ORIGINAL_CARGO_BLOCKS = "CreateAeroFreightOriginalCargoBlocks";
    public static final String REQUIRE_INTACT_CARGO = "CreateAeroFreightRequireIntactCargo";

    private PhysicalCargoService() {
    }

    public ServerSubLevel findLoaded(ServerLevel level, String rawUuid) {
        if (rawUuid == null || rawUuid.isBlank()) return null;
        try {
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) return null;
            var subLevel = container.getSubLevel(UUID.fromString(rawUuid));
            return subLevel instanceof ServerSubLevel cargo && !cargo.isRemoved() ? cargo : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    public boolean isHeldUnloaded(ServerLevel level, String rawUuid) {
        if (rawUuid == null || rawUuid.isBlank()) return false;
        try {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) return false;
            SubLevelHoldingChunkMap holdingMap = container.getHoldingChunkMap();
            return holdingMap != null && holdingMap.getHoldingSubLevel(UUID.fromString(rawUuid)) != null;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public CargoIndexService.CargoLocation currentLocation(ServerLevel level, ActiveFreightOrder order) {
        if (order == null || order.cargoSublevelUuid() == null || order.cargoSublevelUuid().isBlank()) return null;
        return CargoIndexService.locate(level.getServer(), order.cargoSublevelUuid());
    }

    /** 只返回带订单标记的 Sable 货柜所占用的平台。 */
    public Set<BlockPos> occupiedPlatforms(ServerLevel level, Iterable<BlockPos> platforms) {
        Set<BlockPos> targets = new HashSet<>();
        for (BlockPos platform : platforms) {
            if (level.getBlockState(platform).is(GeneratedMod.FREIGHT_PLATFORM.get())) {
                targets.add(platform.immutable());
            }
        }
        if (targets.isEmpty()) return Set.of();

        Set<BlockPos> occupied = new HashSet<>();
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return occupied;

        // 不从当前维度的全部 Sable 子世界开始扫描。先为每个连续平台组建立紧凑查询盒，
        // 再由 Sable 的空间索引返回附近候选；身份和逐格覆盖仍在下方精确校验。
        Set<dev.ryanhcode.sable.sublevel.SubLevel> candidates =
                Collections.newSetFromMap(new IdentityHashMap<>());
        for (Set<BlockPos> group : connectedPlatformGroups(targets)) {
            for (dev.ryanhcode.sable.sublevel.SubLevel candidate :
                    container.queryIntersecting(platformQueryBounds(group))) {
                candidates.add(candidate);
            }
        }
        for (dev.ryanhcode.sable.sublevel.SubLevel subLevel : candidates) {
            if (!(subLevel instanceof ServerSubLevel cargo) || cargo.isRemoved()) continue;
            CompoundTag userData = cargo.getUserDataTag();
            String orderId = userData == null ? "" : userData.getString("GeneratedModOrderId");
            if (orderId.isBlank()) continue;

            cargo.updateBoundingBox();
            BoundingBox3dc bounds = cargo.boundingBox();
            if (bounds == null) continue;
            for (BlockPos platform : targets) {
                if (coversPlatform(bounds, platform)) occupied.add(platform);
            }
        }
        return occupied;
    }

    private static List<Set<BlockPos>> connectedPlatformGroups(Set<BlockPos> platforms) {
        Set<BlockPos> remaining = new HashSet<>(platforms);
        List<Set<BlockPos>> groups = new ArrayList<>();
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        while (!remaining.isEmpty()) {
            BlockPos start = remaining.iterator().next();
            remaining.remove(start);
            Set<BlockPos> group = new HashSet<>();
            group.add(start);
            pending.add(start);
            while (!pending.isEmpty()) {
                BlockPos current = pending.removeFirst();
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    BlockPos neighbour = current.relative(direction);
                    if (remaining.remove(neighbour)) {
                        group.add(neighbour);
                        pending.addLast(neighbour);
                    }
                }
            }
            groups.add(group);
        }
        return groups;
    }

    /** 查询盒覆盖 coversPlatform 允许的平台单元和货物底面高度误差。 */
    private static BoundingBox3d platformQueryBounds(Set<BlockPos> platforms) {
        int minX = platforms.stream().mapToInt(BlockPos::getX).min().orElseThrow();
        int maxX = platforms.stream().mapToInt(BlockPos::getX).max().orElseThrow();
        int minY = platforms.stream().mapToInt(BlockPos::getY).min().orElseThrow();
        int maxY = platforms.stream().mapToInt(BlockPos::getY).max().orElseThrow();
        int minZ = platforms.stream().mapToInt(BlockPos::getZ).min().orElseThrow();
        int maxZ = platforms.stream().mapToInt(BlockPos::getZ).max().orElseThrow();
        return new BoundingBox3d(minX, minY + 0.49D, minZ,
                maxX + 1.0D, maxY + 2.01D, maxZ + 1.0D);
    }

    public boolean matchesOrderAtPlatform(ServerLevel level, BlockPos platformPos, ActiveFreightOrder order) {
        if (order == null || !level.getBlockState(platformPos).is(GeneratedMod.FREIGHT_PLATFORM.get())) return false;
        ServerSubLevel cargo = findLoaded(level, order.cargoSublevelUuid());
        if (cargo == null) return false;
        CompoundTag userData = cargo.getUserDataTag();
        if (userData == null || !order.id().equals(userData.getString("GeneratedModOrderId"))) return false;
        cargo.forceUpdateGlobalBounds();
        BoundingBox3dc bounds = cargo.boundingBox();
        return bounds != null && coversPlatform(bounds, platformPos) && isSupported(level, bounds);
    }

    public boolean isInsideWildStation(ServerLevel level, ServerSubLevel cargo,
                                       List<BlockPos> platformPositions, ActiveFreightOrder order) {
        cargo.updateBoundingBox();
        BoundingBox3dc bounds = cargo.boundingBox();
        if (bounds == null || cargo.isRemoved() || platformPositions.isEmpty()) return false;

        double centerX = (bounds.minX() + bounds.maxX()) * 0.5D;
        double centerZ = (bounds.minZ() + bounds.maxZ()) * 0.5D;
        double rectMinX = platformPositions.stream().mapToInt(BlockPos::getX).min().orElse(0);
        double rectMaxX = platformPositions.stream().mapToInt(BlockPos::getX).max().orElse(0) + 1.0D;
        double rectMinZ = platformPositions.stream().mapToInt(BlockPos::getZ).min().orElse(0);
        double rectMaxZ = platformPositions.stream().mapToInt(BlockPos::getZ).max().orElse(0) + 1.0D;
        if (centerX < rectMinX - 1.0D || centerX > rectMaxX + 1.0D
                || centerZ < rectMinZ - 1.0D || centerZ > rectMaxZ + 1.0D) return false;

        double platformTop = platformPositions.getFirst().getY() + 1.0D;
        if (bounds.minY() < platformTop - 1.0D || bounds.minY() > platformTop + 1.0D) return false;

        var localBounds = cargo.getPlot().getBoundingBox();
        if (localBounds == null) return false;
        double[] actual = sortedDimensions(localBounds.maxX() - localBounds.minX() + 1.0D,
                localBounds.maxY() - localBounds.minY() + 1.0D,
                localBounds.maxZ() - localBounds.minZ() + 1.0D);
        double[] expected = sortedDimensions(order.width(), order.height(), order.length());
        for (int i = 0; i < 3; i++) {
            if (Math.abs(actual[i] - expected[i]) > 1.5D) return false;
        }
        return isSupported(level, bounds);
    }

    public boolean touchesPlatform(BoundingBox3dc bounds, Set<BlockPos> platforms) {
        for (BlockPos platform : platforms) {
            double platformTop = platform.getY() + 1.0D;
            if (bounds.minY() < platformTop - 1.25D || bounds.minY() > platformTop + 1.75D) continue;
            if (bounds.maxX() > platform.getX() && bounds.minX() < platform.getX() + 1.0D
                    && bounds.maxZ() > platform.getZ() && bounds.minZ() < platform.getZ() + 1.0D) return true;
        }
        return false;
    }

    public boolean coversPlatform(BoundingBox3dc bounds, BlockPos platform) {
        int[] footprint = snappedFootprint(bounds);
        int roundedY = footprint[4];
        int floorY = (int) Math.floor(bounds.minY()) - 1;
        return (platform.getY() == roundedY || platform.getY() == floorY)
                && platform.getX() >= footprint[0] && platform.getX() <= footprint[1]
                && platform.getZ() >= footprint[2] && platform.getZ() <= footprint[3];
    }

    public boolean isSupported(ServerLevel level, BoundingBox3dc bounds) {
        if (bounds == null) return false;
        int minX = (int) Math.floor(bounds.minX());
        int maxX = (int) Math.ceil(bounds.maxX()) - 1;
        int minZ = (int) Math.floor(bounds.minZ());
        int maxZ = (int) Math.ceil(bounds.maxZ()) - 1;
        if (maxX < minX || maxZ < minZ) return false;
        int centerX = (minX + maxX) / 2;
        int centerZ = (minZ + maxZ) / 2;
        int bottomY = (int) Math.floor(bounds.minY());
        for (int y = bottomY - 1; y <= bottomY; y++) {
            for (int x = centerX - 1; x <= centerX + 1; x++) {
                for (int z = centerZ - 1; z <= centerZ + 1; z++) {
                    if (level.getBlockState(new BlockPos(x, y, z)).is(GeneratedMod.FREIGHT_PLATFORM.get())) return true;
                }
            }
        }
        return false;
    }

    public RemovalResult remove(ServerLevel level, ActiveFreightOrder order) {
        if (order.orderDimension() == null) {
            // Legacy records have no world field. Search UUIDs in existing containers, never coordinates.
            boolean unavailable = false;
            for (ServerLevel candidate : level.getServer().getAllLevels()) {
                if (SubLevelContainer.getContainer(candidate) == null) {
                    unavailable = true;
                    continue;
                }
                if (findLoaded(candidate, order.cargoSublevelUuid()) != null
                        || isHeldUnloaded(candidate, order.cargoSublevelUuid())) {
                    return removeInLevel(candidate, order);
                }
            }
            return unavailable ? RemovalResult.UNLOADED : RemovalResult.NOT_FOUND;
        }
        return removeInLevel(level, order);
    }

    private RemovalResult removeInLevel(ServerLevel level, ActiveFreightOrder order) {
        ServerSubLevel cargo = findLoaded(level, order.cargoSublevelUuid());
        if (cargo != null) {
            cargo.forceUpdateGlobalBounds();
            BoundingBox3dc bounds = cargo.boundingBox();
            if (bounds == null || !chunksLoaded(level, bounds)) return RemovalResult.UNLOADED;
            remove(level, cargo);
            return cargo.isRemoved() ? RemovalResult.REMOVED : RemovalResult.NOT_FOUND;
        }
        if (isHeldUnloaded(level, order.cargoSublevelUuid())) return RemovalResult.UNLOADED;
        return RemovalResult.NOT_FOUND;
    }

    public boolean removeForDelivery(ServerLevel level, ActiveFreightOrder order) {
        ServerSubLevel cargo = findLoaded(level, order.cargoSublevelUuid());
        if (cargo == null) return false;
        remove(level, cargo);
        return cargo.isRemoved();
    }

    public void remove(ServerLevel level, ServerSubLevel cargo) {
        CargoIndexService.markForDeletion(level, cargo.getUniqueId());
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) container.removeSubLevel(cargo, SubLevelRemovalReason.REMOVED);
    }

    /** Snapshot block types at plot-local positions before Sable moves them out of the world. */
    public static CompoundTag captureOriginalBlocks(ServerLevel level, BlockPos assemblyAnchor,
                                                    List<BlockPos> positions) {
        var positionsByBlock = new HashMap<String, List<Long>>();
        for (BlockPos position : positions) {
            String blockId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(position).getBlock()).toString();
            positionsByBlock.computeIfAbsent(blockId, ignored -> new ArrayList<>())
                    .add(position.subtract(assemblyAnchor).asLong());
        }
        CompoundTag originalBlocks = new CompoundTag();
        positionsByBlock.forEach(originalBlocks::putLongArray);
        return originalBlocks;
    }

    public double cargoIntegrity(ServerSubLevel cargo) {
        CompoundTag userData = cargo.getUserDataTag();
        // Older orders did not retain their original blueprint or the assembly anchor.
        if (userData == null) return 1.0D;
        if (!userData.contains(ORIGINAL_CARGO_BLOCKS, Tag.TAG_COMPOUND)) {
            return userData.getBoolean(REQUIRE_INTACT_CARGO) ? 0.0D : 1.0D;
        }

        CompoundTag originalBlocks = userData.getCompound(ORIGINAL_CARGO_BLOCKS);
        var embeddedLevel = cargo.getPlot().getEmbeddedLevelAccessor();
        int remaining = 0;
        int initial = 0;
        for (String blockId : originalBlocks.getAllKeys()) {
            long[] positions = originalBlocks.getLongArray(blockId);
            initial += positions.length;
            var expected = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(blockId)).orElse(null);
            if (expected == null) continue;
            for (long position : positions) {
                if (embeddedLevel.getBlockState(BlockPos.of(position)).is(expected)) remaining++;
            }
        }
        return integrityRatio(remaining, initial);
    }

    public boolean requiresIntactCargo(ServerSubLevel cargo) {
        CompoundTag userData = cargo.getUserDataTag();
        return userData != null && userData.getBoolean(REQUIRE_INTACT_CARGO);
    }

    /** 只在交货时核对生成时记录的词条外壳位置。 */
    public double modifierIntegrity(ServerLevel level, ServerSubLevel cargo) {
        CompoundTag userData = cargo.getUserDataTag();
        int initial = userData == null ? 0 : userData.getInt(CargoAssembly.INITIAL_MODIFIER_SHELLS);
        if (userData != null && userData.contains(CargoAssembly.INITIAL_MODIFIER_SHELL_POSITIONS, Tag.TAG_LONG_ARRAY)) {
            long[] shellPositions = userData.getLongArray(CargoAssembly.INITIAL_MODIFIER_SHELL_POSITIONS);
            if (shellPositions.length > 0) {
                var embeddedLevel = cargo.getPlot().getEmbeddedLevelAccessor();
                int remaining = 0;
                for (long encodedPosition : shellPositions) {
                    if (embeddedLevel.getBlockState(BlockPos.of(encodedPosition))
                            .is(GeneratedMod.MODIFIER_CARGO_SHELL.get())) remaining++;
                }
                return integrityRatio(remaining, shellPositions.length);
            }
        }

        // 早期 Sable 货柜只保存初始数量，保留一次完整 plot 扫描以兼容该物理货柜元数据。
        var bounds = cargo.getPlot().getBoundingBox();
        if (initial <= 0 || bounds == null) return 1.0D;
        int remaining = 0;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    if (level.getBlockState(new BlockPos(x, y, z))
                            .is(GeneratedMod.MODIFIER_CARGO_SHELL.get())) remaining++;
                }
            }
        }
        return integrityRatio(remaining, initial);
    }

    private static int[] snappedFootprint(BoundingBox3dc bounds) {
        int minX = (int) Math.round(bounds.minX());
        int maxX = (int) Math.round(bounds.maxX()) - 1;
        int minZ = (int) Math.round(bounds.minZ());
        int maxZ = (int) Math.round(bounds.maxZ()) - 1;
        int platformY = (int) Math.round(bounds.minY()) - 1;
        return new int[]{minX, maxX, minZ, maxZ, platformY};
    }

    private static double[] sortedDimensions(double a, double b, double c) {
        double[] values = {a, b, c};
        java.util.Arrays.sort(values);
        return values;
    }

    private static double integrityRatio(int remaining, int initial) {
        if (initial <= 0) return 1.0D;
        return Math.max(0.0D, Math.min(1.0D, remaining / (double) initial));
    }

    private static boolean chunksLoaded(ServerLevel level, BoundingBox3dc bounds) {
        int minX = (int) Math.floor(bounds.minX());
        int maxX = (int) Math.ceil(bounds.maxX()) - 1;
        int minZ = (int) Math.floor(bounds.minZ());
        int maxZ = (int) Math.ceil(bounds.maxZ()) - 1;
        for (int x = minX >> 4; x <= maxX >> 4; x++) {
            for (int z = minZ >> 4; z <= maxZ >> 4; z++) {
                if (!level.hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    public enum RemovalResult {
        REMOVED,
        UNLOADED,
        NOT_FOUND
    }
}
