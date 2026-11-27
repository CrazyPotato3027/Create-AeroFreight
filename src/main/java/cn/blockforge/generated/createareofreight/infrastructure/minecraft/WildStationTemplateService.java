// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import cn.blockforge.generated.createareofreight.WildStationStructureConfig;
import cn.blockforge.generated.createareofreight.infrastructure.config.TemplateDirectories;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;

/** 野外站模板选择、元数据解析和放置的唯一入口。 */
public final class WildStationTemplateService {
    public static final int MAX_HORIZONTAL_RADIUS = 32;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long FAILURE_RETRY_NANOS = TimeUnit.SECONDS.toNanos(10);
    private static volatile Map<Path, Entry> cache = new ConcurrentHashMap<>();

    private WildStationTemplateService() {}

    /** 管理员热加载配置时同时重新读取之后会使用的站点模板及布局元数据。 */
    public static void clearCache() {
        // An in-progress reader may finish using its old immutable entry, but cannot publish
        // stale roots or slices into the new generation after a reload.
        cache = new ConcurrentHashMap<>();
    }

    public static void preloadConfigured() {
        for (var entry : WildStationStructureConfig.entries()) layout(entry.file());
    }

    public record Layout(String file, Vec3i size, BlockPos coreLocal) {
        public int minXOffset() { return -coreLocal.getX(); }
        public int maxXOffset() { return size.getX() - coreLocal.getX() - 1; }
        public int minYOffset() { return -coreLocal.getY(); }
        public int maxYOffset() { return size.getY() - coreLocal.getY() - 1; }
        public int minZOffset() { return -coreLocal.getZ(); }
        public int maxZOffset() { return size.getZ() - coreLocal.getZ() - 1; }
        public BlockPos origin(BlockPos core) { return core.subtract(coreLocal); }
        public int bottomY(BlockPos core) { return core.getY() + minYOffset(); }
        public int coreYAtBottom(int bottomY) { return bottomY + coreLocal.getY(); }
    }

    public record Plan(BlockPos anchor, String file, Layout layout) {}
    /** Prepared roots are private immutable snapshots until explicit reload. */
    private record CachedLayout(Layout layout, net.minecraft.nbt.CompoundTag root, List<BlockPos> checks) {}

    private static final class Entry {
        final Path path;
        volatile CachedLayout prepared;
        volatile ChunkedStationTemplate template;
        long retryAt;
        Entry(Path path) { this.path = path; }

        CachedLayout prepare() {
            CachedLayout snapshot = prepared;
            return snapshot != null ? snapshot : load();
        }

        private synchronized CachedLayout load() {
            if (prepared != null) return prepared;
            if (retryAt != 0 && System.nanoTime() - retryAt < 0) return null;
            try {
                var edges = StationTemplateEdges.prepare(ExternalNbtTemplate.readRoot(path));
                var metadata = ExternalNbtTemplate.inspect(edges.root());
                if (metadata.stationCores().size() != 1)
                    throw new IOException("必须恰好包含一个 dispatch_station，实际为 " + metadata.stationCores().size());
                BlockPos core = metadata.stationCores().getFirst();
                if (core.getX() > MAX_HORIZONTAL_RADIUS || metadata.size().getX() - core.getX() - 1 > MAX_HORIZONTAL_RADIUS
                        || core.getZ() > MAX_HORIZONTAL_RADIUS || metadata.size().getZ() - core.getZ() - 1 > MAX_HORIZONTAL_RADIUS)
                    throw new IOException("水平范围必须全部位于核心 " + MAX_HORIZONTAL_RADIUS + " 格内");
                if (metadata.freightPlatforms().stream().noneMatch(pos -> pos.getY() == core.getY() - 1))
                    throw new IOException("核心下方一格平面没有 freight_platform");
                prepared = new CachedLayout(new Layout(path.getFileName().toString(), metadata.size(), core),
                        edges.root(), edges.boundaryChecks());
                retryAt = 0;
                return prepared;
            } catch (IOException | RuntimeException failure) {
                retryAt = System.nanoTime() + FAILURE_RETRY_NANOS;
                LOGGER.error("无法读取野外配送站模板 {}；10秒内不重复解析，热加载可立即重试", path, failure);
                return null;
            }
        }

        ChunkedStationTemplate template(HolderGetter<Block> blocks) {
            ChunkedStationTemplate snapshot = template;
            return snapshot != null ? snapshot : loadTemplate(blocks);
        }

        private synchronized ChunkedStationTemplate loadTemplate(HolderGetter<Block> blocks) {
            if (template != null) return template;
            if (prepare() == null || retryAt != 0 && System.nanoTime() - retryAt < 0) return null;
            try {
                template = new ChunkedStationTemplate(prepared.root(), blocks);
                retryAt = 0;
                return template;
            } catch (RuntimeException failure) {
                retryAt = System.nanoTime() + FAILURE_RETRY_NANOS;
                LOGGER.error("无法解析野外配送站模板 {}；10秒内不重复解析", path, failure);
                return null;
            }
        }
    }

    private static Entry entry(String file) {
        Path path = TemplateDirectories.resolveNbt(TemplateDirectories.wildStations(), file);
        return path == null ? null : cache.computeIfAbsent(path, Entry::new);
    }

    public static WildStationStructureConfig.Entry select(long seed, ChunkPos candidate) {
        return WildStationStructureConfig.select(seed, candidate);
    }

    public static Layout layout(String file) {
        Entry entry = entry(file);
        CachedLayout prepared = entry == null ? null : entry.prepare();
        return prepared == null ? null : prepared.layout();
    }

    public static java.util.List<BlockPos> boundaryChecks(String file) {
        Entry entry = entry(file);
        CachedLayout prepared = entry == null ? null : entry.prepare();
        return prepared == null ? List.of() : prepared.checks();
    }

    public static BoundingBox bounds(BlockPos core, Layout layout, int supportDepth, int clearanceHeight) {
        int bottomY = layout.bottomY(core);
        return new BoundingBox(core.getX() + layout.minXOffset(), bottomY - supportDepth,
                core.getZ() + layout.minZOffset(), core.getX() + layout.maxXOffset(),
                Math.max(core.getY() + layout.maxYOffset(), bottomY + clearanceHeight),
                core.getZ() + layout.maxZOffset());
    }

    public static boolean place(WorldGenLevel level, BlockPos core, String file, BoundingBox chunkBox,
                                int flags, RandomSource random) {
        Entry entry = entry(file);
        if (entry == null) return false;
        try {
            var blocks = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
            ChunkedStationTemplate template = entry.template(blocks);
            if (template == null) return false;
            return template.place(level, entry.prepare().layout().origin(core), chunkBox, flags, random);
        } catch (RuntimeException exception) {
            LOGGER.error("无法放置野外配送站模板 {}", entry.path, exception);
            return false;
        }
    }
}
