// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.io.IOException;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 读取原版与机械动力蓝图共用的 structure-template NBT 载荷。 */
public final class ExternalNbtTemplate {
    private static final long MAX_TEMPLATE_BYTES = 32L * 1024L * 1024L;

    private ExternalNbtTemplate() {}

    public record Metadata(Vec3i size, List<BlockPos> occupied, List<BlockPos> stationCores,
                           List<BlockPos> freightPlatforms) {
        public Metadata {
            occupied = List.copyOf(occupied);
            stationCores = List.copyOf(stationCores);
            freightPlatforms = List.copyOf(freightPlatforms);
        }
    }

    public record Loaded(StructureTemplate template, Metadata metadata, long lastModified, long fileSize,
                         boolean bundledCargo) {}

    public static Loaded load(Path path, HolderGetter<Block> blocks) throws IOException {
        return loadRoot(path, readRoot(path), blocks);
    }

    static Loaded loadRoot(Path path, CompoundTag root, HolderGetter<Block> blocks) throws IOException {
        return loadRoot(path, root, blocks, false);
    }

    static Loaded loadRoot(Path path, CompoundTag root, HolderGetter<Block> blocks, boolean bundledCargo)
            throws IOException {
        Metadata metadata = inspect(root);
        validateSize(metadata.size());
        StructureTemplate template = new StructureTemplate();
        template.load(blocks, root);
        return new Loaded(template, metadata, Files.getLastModifiedTime(path).toMillis(), Files.size(path), bundledCargo);
    }

    public static Metadata inspect(Path path) throws IOException {
        return inspect(readRoot(path));
    }

    static CompoundTag readRoot(Path path) throws IOException {
        if (path == null || !Files.isRegularFile(path)) throw new IOException("NBT 文件不存在: " + path);
        try {
            return NbtIo.readCompressed(path, NbtAccounter.create(MAX_TEMPLATE_BYTES));
        } catch (IOException compressedFailure) {
            try (DataInputStream input = new DataInputStream(Files.newInputStream(path))) {
                return NbtIo.read(input, NbtAccounter.create(MAX_TEMPLATE_BYTES));
            } catch (IOException plainFailure) {
                plainFailure.addSuppressed(compressedFailure);
                throw plainFailure;
            }
        }
    }

    static Metadata inspect(CompoundTag root) throws IOException {
        ListTag sizeTag = root.getList("size", net.minecraft.nbt.Tag.TAG_INT);
        if (sizeTag.size() != 3) throw new IOException("NBT 缺少三维 size");
        Vec3i size = new Vec3i(sizeTag.getInt(0), sizeTag.getInt(1), sizeTag.getInt(2));
        ListTag palette = root.contains("palette", net.minecraft.nbt.Tag.TAG_LIST)
                ? root.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND)
                : firstPalette(root);
        if (palette.isEmpty()) throw new IOException("NBT 缺少 palette/palettes");
        List<String> blockNames = new ArrayList<>(palette.size());
        for (int i = 0; i < palette.size(); i++) {
            blockNames.add(cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.canonicalId(palette.getCompound(i).getString("Name").toLowerCase(Locale.ROOT)));
        }
        ListTag blocks = root.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
        List<BlockPos> occupied = new ArrayList<>();
        List<BlockPos> cores = new ArrayList<>();
        List<BlockPos> platforms = new ArrayList<>();
        Set<BlockPos> unique = new HashSet<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag entry = blocks.getCompound(i);
            int state = entry.getInt("state");
            if (state < 0 || state >= blockNames.size()) throw new IOException("NBT 方块引用了无效 palette 索引");
            ListTag pos = entry.getList("pos", net.minecraft.nbt.Tag.TAG_INT);
            if (pos.size() != 3) throw new IOException("NBT 方块缺少三维 pos");
            BlockPos local = new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
            if (local.getX() < 0 || local.getY() < 0 || local.getZ() < 0
                    || local.getX() >= size.getX() || local.getY() >= size.getY() || local.getZ() >= size.getZ()) {
                throw new IOException("NBT 方块坐标超出 size: " + local);
            }
            if (!unique.add(local)) throw new IOException("NBT 存在重复方块坐标: " + local);
            String name = blockNames.get(state);
            if (!name.equals("minecraft:air") && !name.equals("minecraft:structure_void")) occupied.add(local);
            if (name.equals("create_aerofreight:dispatch_station")) cores.add(local);
            if (name.equals("create_aerofreight:freight_platform")) platforms.add(local);
        }
        if (occupied.isEmpty()) throw new IOException("NBT 没有可放置方块");
        return new Metadata(size, occupied, cores, platforms);
    }

    private static ListTag firstPalette(CompoundTag root) {
        ListTag palettes = root.getList("palettes", net.minecraft.nbt.Tag.TAG_LIST);
        return palettes.isEmpty() ? new ListTag() : palettes.getList(0);
    }

    private static void validateSize(Vec3i size) throws IOException {
        if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1) {
            throw new IOException("NBT 尺寸必须全部大于零: "
                    + size.getX() + "x" + size.getY() + "x" + size.getZ());
        }
    }
}
