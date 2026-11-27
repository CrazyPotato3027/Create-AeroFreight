// SPDX-License-Identifier: MPL-2.0

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

// Run with JDK 21: java tests/CargoShellResourceRegression.java .
/** 验证货柜外壳统一的金属边框、小型货柜的独立面板及全部连接方向。 */
public final class CargoShellResourceRegression {
    private static final List<String> RIMS = List.of(
            "up_north", "up_south", "up_west", "up_east",
            "down_north", "down_south", "down_west", "down_east",
            "north_west", "north_east", "south_west", "south_east");

    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        Path assets = root.resolve("src/main/resources/assets/create_aerofreight");
        Path blockstates = assets.resolve("blockstates");
        Path models = assets.resolve("models/block");
        Path textures = assets.resolve("textures/block");

        for (String variant : List.of("medium", "large", "yellow")) {
            String state = Files.readString(blockstates.resolve("cargo_shell_" + variant + ".json"));
            require(count(state, "\"model\"") == 13,
                    variant + " shell must keep one panel and twelve conditional rims");
            require(state.contains("block/cargo_shell_" + variant + "_panel"),
                    variant + " shell lost its panel model");
            for (String rim : RIMS) {
                require(state.contains("block/cargo_rim_outer/" + rim),
                        variant + " shell lost shared rim " + rim);
            }
            require(!state.contains("cargo_shell_" + variant + "_rim_"),
                    variant + " shell still references duplicate rim wrappers");
            try (var duplicates = Files.list(models)) {
                require(duplicates.noneMatch(path -> path.getFileName().toString()
                                .startsWith("cargo_shell_" + variant + "_rim_")),
                        variant + " duplicate rim wrappers must be removed");
            }
        }

        String smallState = Files.readString(blockstates.resolve("cargo_shell_small.json"));
        for (String rim : RIMS) {
            require(smallState.contains("block/cargo_shell_small_rim_" + rim),
                    "small shell lost conditional rim " + rim);
            String wrapper = Files.readString(models.resolve("cargo_shell_small_rim_" + rim + ".json"));
            require(wrapper.contains("block/cargo_rim/" + rim)
                            && wrapper.contains("block/cargo_shell_small"),
                    "small shell must retain its frame wrapper and shared rim geometry");
            String shared = Files.readString(models.resolve("cargo_rim/" + rim + ".json"));
            require(shared.contains("\"texture\": \"#frame\"")
                            && shared.contains("block/cargo_shell_shared/rim_metal"),
                    "shared rim must define common metal frame texture: " + rim);
        }

        BufferedImage metal = readTexture(textures.resolve("cargo_shell_shared/rim_metal.png"));
        for (String variant : List.of("medium", "large", "yellow")) {
            BufferedImage source = readTexture(textures.resolve("cargo_shell_" + variant + "/shell.png"));
            require(equalEdges(metal, source), variant + " shell edge pixels differ from shared metal rim");
        }
        require(equalEdges(metal, readTexture(textures.resolve("cargo_shell_small/shell.png"))),
                "small shell must use the approved metal edging while keeping its wooden panels");

        for (String variant : List.of("medium", "large", "yellow")) {
            verifyPanelArtwork(readTexture(textures.resolve("cargo_shell_" + variant + "/panel.png")), variant);
        }
        verifyPanelArtwork(readTexture(textures.resolve("modifier_cargo_shell/panel.png")), "modifier");

        String shellSource = Files.readString(root.resolve(
                "src/main/java/cn/blockforge/generated/createareofreight/block/CargoShellBlock.java"));
        require(shellSource.contains("protected InteractionResult useWithoutItem")
                        && shellSource.contains("return InteractionResult.PASS;"),
                "cargo shells must ignore empty-hand right clicks without showing the cargo help message");

        verifyMiningProperties(root);

        System.out.println("货柜外壳资源回归通过：边框资源正常，五种外壳和机械框架均可挖掘、无适配工具且无掉落。");
    }

    private static void verifyMiningProperties(Path root) throws Exception {
        Path sourcePath = root.resolve(
                "src/main/java/cn/blockforge/generated/createareofreight/GeneratedMod.java");
        String source = Files.readString(sourcePath);
        String pickaxeTag = Files.readString(root.resolve(
                "src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json"));
        String ironTag = Files.readString(root.resolve(
                "src/main/resources/data/minecraft/tags/block/needs_iron_tool.json"));
        Path lootTables = root.resolve(
                "src/main/resources/data/create_aerofreight/loot_table/blocks");

        for (String id : List.of("cargo_shell_small", "cargo_shell_medium", "cargo_shell_large",
                "cargo_shell_yellow", "modifier_cargo_shell", "cargo_frame")) {
            int start = source.indexOf("\"" + id + "\"");
            int end = start < 0 ? -1 : source.indexOf(")));", start);
            require(start >= 0 && end >= 0, "missing cargo shell registration: " + id);
            String registration = source.substring(start, end);
            require(registration.contains(".strength(1.5f, 3600000.0f)"),
                    id + " must use the wild dispatch station mining hardness");
            require(registration.contains(".requiresCorrectToolForDrops()"),
                    id + " must require a correct tool for drops");
            require(registration.contains(".noLootTable()"),
                    id + " must explicitly disable drops");
            require(pickaxeTag.contains("create_aerofreight:" + id)
                            && ironTag.contains("create_aerofreight:" + id),
                    id + " must require an iron-tier pickaxe");
            require(Files.notExists(lootTables.resolve(id + ".json")),
                    id + " must not provide a block loot table");
        }
    }

    private static BufferedImage readTexture(Path path) throws Exception {
        BufferedImage image = ImageIO.read(path.toFile());
        require(image != null && image.getWidth() == 16 && image.getHeight() == 16,
                "cargo rim texture must be a readable 16x16 PNG: " + path);
        return image;
    }

    private static boolean equalEdges(BufferedImage first, BufferedImage second) {
        if (first.getWidth() != second.getWidth() || first.getHeight() != second.getHeight()) return false;
        int width = first.getWidth();
        int height = first.getHeight();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (x != 0 && x != width - 1 && y != 0 && y != height - 1) continue;
                if (first.getRGB(x, y) != second.getRGB(x, y)) return false;
            }
        }
        return true;
    }

    private static void verifyPanelArtwork(BufferedImage image, String variant) {
        int[][] seamDots = {{1, 1}, {14, 1}, {1, 14}, {14, 14}};
        for (int[] point : seamDots) {
            int colour = image.getRGB(point[0], point[1]);
            int red = colour >> 16 & 0xFF;
            int green = colour >> 8 & 0xFF;
            int blue = colour & 0xFF;
            require((red + green + blue) / 3 >= 40,
                    variant + " panel restored a near-black seam dot at " + point[0] + "," + point[1]);
        }
        for (int offset = 0; offset < 16; offset++) {
            require(image.getRGB(offset, 0) == image.getRGB(offset, 15),
                    variant + " panel top and bottom edges must remain seamless");
            require(image.getRGB(0, offset) == image.getRGB(15, offset),
                    variant + " panel left and right edges must remain seamless");
        }
        require(image.getRGB(3, 8) != image.getRGB(5, 8)
                        && image.getRGB(9, 8) != image.getRGB(11, 8),
                variant + " panel must preserve its three vertical raised ribs");
    }

    private static int count(String source, String needle) {
        int result = 0;
        for (int index = 0; (index = source.indexOf(needle, index)) >= 0; index += needle.length()) result++;
        return result;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
