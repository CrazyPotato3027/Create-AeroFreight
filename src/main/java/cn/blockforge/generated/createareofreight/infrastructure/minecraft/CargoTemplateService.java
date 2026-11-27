// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import cn.blockforge.generated.createareofreight.infrastructure.config.TemplateDirectories;
import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 按文件时间缓存货柜模板；读取完全由本模组完成，不向 Create 蓝图系统注册目录。 */
public final class CargoTemplateService {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<Path, ExternalNbtTemplate.Loaded> CACHE = new ConcurrentHashMap<>();
    private static final Map<Path, ExternalNbtTemplate.Metadata> METADATA_CACHE = new ConcurrentHashMap<>();

    private CargoTemplateService() {}

    /** 管理员热加载配置时同时重新读取之后会使用的外部货柜模板。 */
    public static void clearCache() {
        CACHE.clear();
        METADATA_CACHE.clear();
    }

    public static String defaultTemplate(int width, int height, int length) {
        if (width == 1 && height == 1 && length == 1) return "small.nbt";
        if (width == 2 && height == 2 && length == 3) return "medium.nbt";
        if (width == 3 && height == 3 && length == 5) return "large.nbt";
        if (width == 3 && height == 3 && length == 11) return "docking.nbt";
        return "";
    }

    public static ExternalNbtTemplate.Loaded load(String configuredName, int width, int height, int length,
                                                  HolderGetter<Block> blocks) {
        String requested = configuredName == null || configuredName.isBlank()
                ? defaultTemplate(width, height, length) : configuredName;
        Path path = TemplateDirectories.resolveNbt(TemplateDirectories.cargos(), requested);
        if (path == null) return null;
        try {
            ExternalNbtTemplate.Loaded cached = CACHE.get(path);
            if (cached == null) {
                CompoundTag root = ExternalNbtTemplate.readRoot(path);
                ExternalNbtTemplate.Loaded parsed = ExternalNbtTemplate.loadRoot(path, root, blocks,
                        matchesBundledCargo(path, root));
                ExternalNbtTemplate.Loaded existing = CACHE.putIfAbsent(path, parsed);
                cached = existing == null ? parsed : existing;
                METADATA_CACHE.putIfAbsent(path, cached.metadata());
            }
            Vec3i actual = cached.metadata().size();
            if (actual.getX() != width || actual.getY() != height || actual.getZ() != length) {
                LOGGER.error("货柜模板 {} 的尺寸为 {}x{}x{}，订单要求 {}x{}x{}", path,
                        actual.getX(), actual.getY(), actual.getZ(), width, height, length);
                return null;
            }
            return cached;
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("无法读取货柜模板 {}", path, exception);
            return null;
        }
    }

    private static boolean matchesBundledCargo(Path path, CompoundTag root) throws IOException {
        String resource = TemplateDirectories.bundledCargoResource(path);
        if (resource == null) return false;
        try (InputStream input = CargoTemplateService.class.getResourceAsStream(resource)) {
            if (input == null) throw new IOException("缺少内置货柜模板: " + resource);
            return root.equals(NbtIo.readCompressed(input, NbtAccounter.create(32L * 1024L * 1024L)));
        }
    }

    /** 词条货物只能读取独立 modifier 子目录，避免与普通订单模板互相覆盖。 */
    public static ExternalNbtTemplate.Loaded loadModifier(String configuredName, int width, int height, int length,
                                                          HolderGetter<Block> blocks) {
        String requested = configuredName == null || configuredName.isBlank()
                ? "d" + width + "_l" + length + ".nbt" : configuredName;
        return loadFromDirectory(TemplateDirectories.modifierCargos(), requested, width, height, length, blocks);
    }

    private static ExternalNbtTemplate.Loaded loadFromDirectory(Path directory, String requested,
                                                                 int width, int height, int length,
                                                                 HolderGetter<Block> blocks) {
        Path path = TemplateDirectories.resolveNbt(directory, requested);
        if (path == null) return null;
        try {
            ExternalNbtTemplate.Loaded cached = CACHE.get(path);
            if (cached == null) {
                ExternalNbtTemplate.Loaded parsed = ExternalNbtTemplate.load(path, blocks);
                ExternalNbtTemplate.Loaded existing = CACHE.putIfAbsent(path, parsed);
                cached = existing == null ? parsed : existing;
                METADATA_CACHE.putIfAbsent(path, cached.metadata());
            }
            Vec3i actual = cached.metadata().size();
            if (actual.getX() != width || actual.getY() != height || actual.getZ() != length) {
                LOGGER.error("词条货柜模板 {} 的尺寸为 {}x{}x{}，订单要求 {}x{}x{}", path,
                        actual.getX(), actual.getY(), actual.getZ(), width, height, length);
                return null;
            }
            return cached;
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("无法读取词条货柜模板 {}", path, exception);
            return null;
        }
    }

    public static int[] configuredSize(String configuredName) {
        Path path = TemplateDirectories.resolveNbt(TemplateDirectories.cargos(), configuredName);
        if (path == null) return null;
        try {
            ExternalNbtTemplate.Metadata metadata = METADATA_CACHE.get(path);
            if (metadata == null) {
                ExternalNbtTemplate.Metadata parsed = ExternalNbtTemplate.inspect(path);
                ExternalNbtTemplate.Metadata existing = METADATA_CACHE.putIfAbsent(path, parsed);
                metadata = existing == null ? parsed : existing;
            }
            Vec3i size = metadata.size();
            return new int[]{size.getX(), size.getY(), size.getZ()};
        } catch (IOException | RuntimeException exception) {
            return null;
        }
    }
}
