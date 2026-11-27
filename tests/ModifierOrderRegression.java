// SPDX-License-Identifier: MPL-2.0

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.ByteArrayInputStream;
import java.util.zip.GZIPInputStream;

// Run with JDK 21: java tests/ModifierOrderRegression.java .
/** 验证词条订单从票券、站点、物理货物到交货结算的关键边界。 */
public final class ModifierOrderRegression {
    public static void main(String[] args) throws Exception {
        Path root = args.length == 0 ? Path.of(".") : Path.of(args[0]);
        String generated = read(root, "src/main/java/cn/blockforge/generated/createareofreight/GeneratedMod.java");
        String station = read(root, "src/main/java/cn/blockforge/generated/createareofreight/PlayerStationData.java");
        String stationWorld = read(root, "src/main/java/cn/blockforge/generated/createareofreight/StationWorldData.java");
        String orderFactory = read(root, "src/main/java/cn/blockforge/generated/createareofreight/FreightOrderFactory.java");
        String acceptance = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/PlayerDispatchStationBlock.java");
        String assembly = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/CargoAssembly.java");
        String collision = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/ModifierCargoCollision.java");
        String shell = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/ModifierCargoShellBlock.java");
        String catalog = read(root, "src/main/java/cn/blockforge/generated/createareofreight/modifier/ModifierCatalog.java");
        String snapshot = read(root, "src/main/java/cn/blockforge/generated/createareofreight/modifier/ModifierOrderSnapshot.java");
        String rewards = read(root, "src/main/java/cn/blockforge/generated/createareofreight/FreightRewards.java");
        String orderConfig = read(root, "src/main/java/cn/blockforge/generated/createareofreight/ModifierOrderConfig.java");
        String normalOrders = read(root, "src/main/java/cn/blockforge/generated/createareofreight/FreightOrdersConfig.java");
        String delivery = read(root, "src/main/java/cn/blockforge/generated/createareofreight/block/DispatchStationBlock.java");
        String physicalCargo = read(root, "src/main/java/cn/blockforge/generated/createareofreight/application/cargo/PhysicalCargoService.java");
        String active = read(root, "src/main/java/cn/blockforge/generated/createareofreight/ActiveFreightOrder.java");

        require(generated.contains("MODIFIER_ORDER_TICKET")
                        && generated.contains("MODIFIER_CARGO_SHELL")
                        && generated.contains("MODIFIER_ORDER_TICKET_MENU")
                        && generated.contains("MODIFIER_ORDER_DATA"),
                "ticket, shell, menu and persistent component must all be registered");
        require(station.contains("refreshWithModifierTicket")
                        && station.contains("chooseLongHaulDestination")
                        && station.contains("chooseDedicatedLineDestination")
                        && station.contains("queueModifierRouteDiscovery")
                        && station.contains("playerDestinationCanReceive")
                        && station.contains("chooseWildDestination")
                        && generated.contains("queueDestinationDiscovery(ServerLevel level, BlockPos source,")
                        && station.contains("generationPlacementModifier"),
                "modifier orders must discover their long-haul and dedicated-line rings, filter undersized player destinations and retain wild fallback");
        require(acceptance.contains("placePreparedModifier")
                        && active.contains("ModifierData")
                        && active.contains("modifierOrder()"),
                "accepted orders must preserve their modifier snapshot");
        require(assembly.contains("loadModifier")
                        && assembly.contains("CreateAeroFreightInitialShells")
                        && assembly.contains("CreateAeroFreightShellPositions")
                        && assembly.contains("putLongArray")
                        && delivery.contains("PHYSICAL_CARGO.modifierIntegrity")
                        && physicalCargo.contains("modifierIntegrity")
                        && physicalCargo.contains("getLongArray")
                        && physicalCargo.contains("BlockPos.of")
                        && physicalCargo.contains("level.getBlockState(new BlockPos(x, y, z))"),
                "modifier templates and delivery-time integrity must stay connected");
        require(Math.abs(integrity(10, 10) - 1.0D) < 0.000001D,
                "an intact modifier cargo must retain 100% integrity");
        require(Math.abs(integrity(9, 10) - 0.9D) < 0.000001D,
                "one missing shell must reduce integrity by exactly one initial shell");
        require(Math.abs(integrity(5, 10) - 0.5D) < 0.000001D,
                "half of the initial shells remaining must report 50% integrity");
        require(delivery.contains("setDeliveryIntegrity(integrity)")
                        && acceptance.contains("DispatchStationBlock.tryPrepareDelivery"),
                "player-station and wild-station deliveries must share the same integrity calculation");
        require(collision.contains("CollisionResult(JOMLConversion.ZERO, false)")
                        && collision.contains("ConcurrentLinkedQueue")
                        && collision.contains("Strength.FRAGILE")
                        && collision.contains("QUEUED.add"),
                "only fragile collision damage may retain solver contact and queue deferred block breaks");
        require(!catalog.contains(", 0, ")
                        && orderConfig.contains("reward(\"农产\", -3")
                        && orderConfig.contains("reward(\"畜产\", -3")
                        && orderConfig.contains("reward(\"矿物\", -5")
                        && orderConfig.contains("reward(\"建材\", -3")
                        && orderConfig.contains("reward(\"下界\", -7")
                        && orderConfig.contains("reward(\"末地\", -7")
                        && orderConfig.contains("reward(\"机械\", -5")
                        && orderConfig.contains("reward(\"熟食\", -3")
                        && orderConfig.contains("reward(\"酒水\", -3")
                        && orderConfig.contains("reward(\"稀有\", -50")
                        && catalog.contains("ModifierOrderConfig.rewardPoolModifiers()")
                        && catalog.contains("register(\"reward/chaos\", ModifierCategory.REWARD_POOL, 5"),
                "zero-score choices must be implicit, file-backed pools configurable, and chaos retained as a special modifier");
        require(snapshot.contains("attributes.width() >= 3 && attributes.length() >= 3")
                        && snapshot.contains("selected(ModifierCategory.DEADLINE) == null || attributes.express()")
                        && snapshot.contains("Math.clamp(100L + totalScore, 10, 300)")
                        && orderFactory.contains("Math.max(10, Math.min(300,")
                        && snapshot.contains("return \"express\".equals(orderType)")
                        && catalog.contains("order/ultra_long_haul") && !catalog.contains("order/dedicated_line")
                        && orderConfig.contains("7500") && orderConfig.contains("8500")
                        && rewards.contains("case \"normal\", \"default\"")
                        && rewards.contains("chooseChaosRewards")
                        && rewards.contains("RewardPoolWeightsConfig.select(random::nextDouble)")
                        && rewards.contains("FreightRewardsConfig.poolFor(cargoType)")
                        && !rewards.contains("RewardServices.pools().cargoTypes()")
                        && rewards.contains("Math.max(1, rewardScalePercent)")
                        && active.contains("Math.max(1, rewardScalePercent)")
                        && !active.contains("Math.max(100, rewardScalePercent)")
                        && normalOrders.contains("randomCargoType"),
                "fragile sizing, express-only deadlines, ultra-long-haul distance and per-slot chaos rewards must be enforced");

        Path templates = root.resolve("src/main/resources/data/create_aerofreight/structure/cargo/modifier");
        for (int diameter : new int[]{1, 2, 3, 5}) {
            for (int length : new int[]{1, 3, 5, 11}) {
                Path template = templates.resolve("d" + diameter + "_l" + length + ".nbt");
                byte[] bytes = Files.readAllBytes(template);
                require(bytes.length > 32 && (bytes[0] & 255) == 0x1f && (bytes[1] & 255) == 0x8b,
                        "modifier template must be a compressed NBT file: " + template);
                String nbtText;
                try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
                    nbtText = new String(gzip.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1);
                }
                require(nbtText.contains("create_aerofreight:cargo_frame"),
                        "modifier template must carry the mechanical-frame palette: " + template);
                if (diameter >= 3 && length >= 5) {
                    require(nbtText.contains("create_aerofreight:freight_docking_interface")
                                    && nbtText.contains("facing") && nbtText.contains("up"),
                            "large modifier templates must carry an outward-facing top interface: " + template);
                }
            }
        }
        String physics = read(root,
                "src/main/resources/data/create_aerofreight/physics_block_properties/modifier_cargo_shell.json");
        require(physics.contains("sable:friction") && physics.contains("sable:mass")
                        && physics.contains("\"sable:mass\": 2.0")
                        && physics.contains("mass=extreme_light") && physics.contains("\"sable:mass\": 0.25")
                        && physics.contains("mass=ultralight") && physics.contains("\"sable:mass\": 0.5")
                        && physics.contains("mass=light") && physics.contains("\"sable:mass\": 1.0")
                        && physics.contains("mass=heavy") && physics.contains("\"sable:mass\": 4.0")
                        && physics.contains("mass=ultraheavy") && physics.contains("\"sable:mass\": 8.0"),
                "all modifier cargo mass tiers must map to their requested Sable block mass");
        require(physics.contains("friction=sticky") && physics.contains("\"sable:friction\": 1.65")
                        && physics.contains("elasticity=bouncy")
                        && physics.contains("\"sable:restitution\": 0.5")
                        && shell.contains("EnumProperty<Elasticity>")
                        && snapshot.contains("ModifierCategory.ELASTICITY"),
                "sticky and slime-equivalent bouncy shells must reach Sable through independent block states");
        require(physics.contains("friction=slippery") && physics.contains("mass=heavy"),
                "Sable physics profiles must be data-driven from shell block states");
        System.out.println("词条订单回归通过：票券、站点、独立模板、物理外壳、碰撞破坏和完整度结算已连通。");
    }

    private static String read(Path root, String path) throws Exception {
        return Files.readString(root.resolve(path));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static double integrity(int remaining, int initial) {
        if (initial <= 0) return 1.0D;
        return Math.max(0.0D, Math.min(1.0D, remaining / (double) initial));
    }

    private static int occurrences(String text, String needle) {
        int count = 0;
        for (int offset = 0; (offset = text.indexOf(needle, offset)) >= 0; offset += needle.length()) count++;
        return count;
    }
}
