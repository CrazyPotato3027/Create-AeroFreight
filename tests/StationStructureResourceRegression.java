// SPDX-License-Identifier: MPL-2.0

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

// Run with JDK 21: java tests/StationStructureResourceRegression.java .
/** 验证默认配送站 NBT 的尺寸、核心方块和战利品契约。 */
public final class StationStructureResourceRegression {
    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        Path resource = root.resolve(
                "src/main/resources/data/create_aerofreight/structure/freight_station/default.nbt");
        require(Files.isRegularFile(resource), "missing default station structure resource");

        Map<String, Object> structure;
        try (DataInputStream input = new DataInputStream(new GZIPInputStream(Files.newInputStream(resource)))) {
            require(input.readUnsignedByte() == 10, "structure root must be a compound tag");
            input.readUTF();
            structure = compound(input);
        }

        require(List.of(7, 6, 17).equals(structure.get("size")), "station template size must remain 7x6x17");
        List<?> palette = list(structure, "palette");
        List<?> blocks = list(structure, "blocks");
        require(palette.size() == 23, "station template palette changed unexpectedly");
        require(blocks.size() == 197, "station template block count changed unexpectedly");
        require(list(structure, "entities").isEmpty(), "station template must not contain entities");

        int coreState = paletteState(palette, "create_aerofreight:dispatch_station");
        require(hasBlock(blocks, coreState, List.of(2, 1, 1)),
                "dispatch station core must remain at relative position 2,1,1");
        int platformStates = countPalettePrefix(palette, "create_aerofreight:freight_platform");
        require(platformStates == 9, "station template must keep all nine connected platform states");

        int barrelState = paletteState(palette, "minecraft:barrel");
        int lootBarrels = 0;
        for (Object value : blocks) {
            Map<?, ?> block = map(value);
            if (((Number) block.get("state")).intValue() != barrelState) continue;
            Map<?, ?> nbt = map(block.get("nbt"));
            require("minecraft:barrel".equals(nbt.get("id")), "barrel block entity ID is missing");
            require("create_aerofreight:chests/freight_station_barrel".equals(nbt.get("LootTable")),
                    "station barrel must keep its freight loot table");
            lootBarrels++;
        }
        require(lootBarrels == 3, "station template must contain three loot barrels");

        Path cargoDirectory = root.resolve("src/main/resources/data/create_aerofreight/structure/cargo");
        assertCargo(cargoDirectory.resolve("small.nbt"), List.of(1, 1, 1), 1,
                "create_aerofreight:cargo_shell_small");
        assertCargo(cargoDirectory.resolve("medium.nbt"), List.of(2, 2, 3), 12,
                "create_aerofreight:cargo_shell_medium");
        assertCargo(cargoDirectory.resolve("large.nbt"), List.of(3, 3, 5), 45,
                "create_aerofreight:cargo_shell_large");
        Map<String, Object> docking = assertCargo(cargoDirectory.resolve("docking.nbt"), List.of(3, 3, 11), 99,
                "create_aerofreight:cargo_shell_yellow");
        List<?> dockingPalette = list(docking, "palette");
        int frameState = paletteState(dockingPalette, "create_aerofreight:cargo_frame");
        int interfaceState = paletteState(dockingPalette, "create_aerofreight:freight_docking_interface");
        require(countBlocks(list(docking, "blocks"), frameState) >= 2,
                "docking cargo NBT must replace both internal functional blocks with mechanical frames");
        require(hasBlock(list(docking, "blocks"), interfaceState, List.of(1, 2, 5)),
                "docking cargo NBT must fill its top-shell gap with a freight interface");
        require("up".equals(paletteProperty(dockingPalette, interfaceState, "facing")),
                "docking cargo top interface must face outward/up");
        require(!hasPaletteState(dockingPalette, "simulated:docking_connector")
                        && !hasPaletteState(dockingPalette, "minecraft:redstone_block"),
                "docking cargo NBT must not retain its old connector or activation block");
        Path modifierDirectory = cargoDirectory.resolve("modifier");
        for (int diameter : new int[]{3, 5}) {
            for (int length : new int[]{5, 11}) {
                Map<String, Object> modifier = assertCargo(
                        modifierDirectory.resolve("d" + diameter + "_l" + length + ".nbt"),
                        List.of(diameter, diameter, length), diameter * diameter * length,
                        "create_aerofreight:cargo_shell_yellow");
                List<?> modifierPalette = list(modifier, "palette");
                int modifierInterface = paletteState(modifierPalette,
                        "create_aerofreight:freight_docking_interface");
                require(hasBlock(list(modifier, "blocks"), modifierInterface,
                                List.of(diameter / 2, diameter - 1, length / 2)),
                        "large modifier cargo must place its interface at the top center");
                require("up".equals(paletteProperty(modifierPalette, modifierInterface, "facing")),
                        "large modifier cargo interface must face outward/up");
            }
        }
        String directorySource = Files.readString(root.resolve(
                "src/main/java/cn/blockforge/generated/createareofreight/infrastructure/config/TemplateDirectories.java"));
        require(!directorySource.contains("StandardCopyOption.COPY_ATTRIBUTES"),
                "bundled InputStream resources must not request unsupported COPY_ATTRIBUTES");
        System.out.println("结构资源回归通过：默认野外站与 4 种独立货柜 NBT 均有效。");
    }

    private static Map<String, Object> assertCargo(Path path, List<Integer> size, int blockCount,
                                                    String shell) throws Exception {
        require(Files.isRegularFile(path), "missing cargo NBT: " + path.getFileName());
        Map<String, Object> root;
        try (DataInputStream input = new DataInputStream(new GZIPInputStream(Files.newInputStream(path)))) {
            require(input.readUnsignedByte() == 10, "cargo root must be a compound");
            input.readUTF();
            root = compound(input);
        }
        require(size.equals(root.get("size")), "cargo size mismatch: " + path.getFileName());
        require(list(root, "blocks").size() == blockCount, "cargo block count mismatch: " + path.getFileName());
        require(list(root, "entities").isEmpty(), "cargo template must not contain entities");
        List<?> palette = list(root, "palette");
        int shellState = paletteState(palette, shell);
        require(hasBlock(list(root, "blocks"), shellState, List.of(0, 0, 0)),
                "cargo local origin must be an assembly block: " + path.getFileName());
        return root;
    }

    private static int paletteState(List<?> palette, String name) {
        for (int i = 0; i < palette.size(); i++) {
            if (name.equals(map(palette.get(i)).get("Name"))) return i;
        }
        throw new AssertionError("missing palette state: " + name);
    }

    private static int countPalettePrefix(List<?> palette, String prefix) {
        int count = 0;
        for (Object value : palette) {
            if (String.valueOf(map(value).get("Name")).startsWith(prefix)) count++;
        }
        return count;
    }

    private static boolean hasPaletteState(List<?> palette, String name) {
        for (Object value : palette) {
            if (name.equals(map(value).get("Name"))) return true;
        }
        return false;
    }

    private static Object paletteProperty(List<?> palette, int state, String property) {
        Map<?, ?> properties = map(map(palette.get(state)).get("Properties"));
        return properties.get(property);
    }

    private static boolean hasBlock(List<?> blocks, int state, List<Integer> pos) {
        for (Object value : blocks) {
            Map<?, ?> block = map(value);
            if (((Number) block.get("state")).intValue() == state && pos.equals(block.get("pos"))) return true;
        }
        return false;
    }

    private static int countBlocks(List<?> blocks, int state) {
        int count = 0;
        for (Object value : blocks) {
            if (((Number) map(value).get("state")).intValue() == state) count++;
        }
        return count;
    }

    @SuppressWarnings("unchecked")
    private static Map<?, ?> map(Object value) {
        require(value instanceof Map<?, ?>, "expected compound tag");
        return (Map<?, ?>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<?> list(Map<String, Object> compound, String name) {
        Object value = compound.get(name);
        require(value instanceof List<?>, "missing list tag: " + name);
        return (List<?>) value;
    }

    private static Map<String, Object> compound(DataInputStream input) throws IOException {
        Map<String, Object> result = new LinkedHashMap<>();
        while (true) {
            int type = input.readUnsignedByte();
            if (type == 0) return result;
            result.put(input.readUTF(), payload(input, type));
        }
    }

    private static Object payload(DataInputStream input, int type) throws IOException {
        return switch (type) {
            case 1 -> input.readByte();
            case 2 -> input.readShort();
            case 3 -> input.readInt();
            case 4 -> input.readLong();
            case 5 -> input.readFloat();
            case 6 -> input.readDouble();
            case 7 -> input.readNBytes(length(input));
            case 8 -> input.readUTF();
            case 9 -> listPayload(input);
            case 10 -> compound(input);
            case 11 -> intArray(input);
            case 12 -> longArray(input);
            default -> throw new IOException("unsupported NBT tag type: " + type);
        };
    }

    private static List<Object> listPayload(DataInputStream input) throws IOException {
        int elementType = input.readUnsignedByte();
        int length = length(input);
        List<Object> result = new ArrayList<>(length);
        for (int i = 0; i < length; i++) result.add(payload(input, elementType));
        return result;
    }

    private static List<Integer> intArray(DataInputStream input) throws IOException {
        int length = length(input);
        List<Integer> result = new ArrayList<>(length);
        for (int i = 0; i < length; i++) result.add(input.readInt());
        return result;
    }

    private static List<Long> longArray(DataInputStream input) throws IOException {
        int length = length(input);
        List<Long> result = new ArrayList<>(length);
        for (int i = 0; i < length; i++) result.add(input.readLong());
        return result;
    }

    private static int length(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length < 0 || length > 1_000_000) throw new IOException("invalid NBT length: " + length);
        return length;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
