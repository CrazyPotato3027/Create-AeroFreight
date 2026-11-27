// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.block.DispatchStationBlock;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackCustomizer;
import cn.blockforge.generated.createareofreight.api.reward.RewardStackContext;
import cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import cn.blockforge.generated.createareofreight.infrastructure.network.ReturnOrderOrigins;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.BlockPos;
import java.nio.file.Files;
import java.nio.file.Path;
import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.FreightRewards;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightLifecycleEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import java.lang.reflect.*;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercises actual boundary calculations and legacy world selection; no live save or chunks are used. */
public final class AuditSafetyRegression {
    public static void main(String[] args) throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Exercise the stateless early return without creating an unregistered Item in the frozen vanilla registry.
        Class<?> unsafeType = Class.forName("sun.misc.Unsafe");
        Field unsafeField = unsafeType.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var friendshipCard = (cn.blockforge.generated.createareofreight.item.FriendshipCardItem)
                unsafeType.getMethod("allocateInstance", Class.class).invoke(unsafeField.get(null),
                        cn.blockforge.generated.createareofreight.item.FriendshipCardItem.class);
        var noPlayer = new net.minecraft.world.item.context.UseOnContext(null, null,
                net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.ZERO,
                        net.minecraft.core.Direction.UP, BlockPos.ZERO, false));
        require(friendshipCard.useOn(noPlayer) == net.minecraft.world.InteractionResult.PASS,
                "automated use without a player must safely pass before accessing the world or station data");
        Class<?> profile = Class.forName(FreightRewards.class.getName() + "$RewardProfile");
        Constructor<?> constructor = profile.getDeclaredConstructor(int.class, int.class);
        constructor.setAccessible(true);
        Method scaled = FreightRewards.class.getDeclaredMethod("scaledRewardCount", profile, int.class, double.class, boolean.class);
        scaled.setAccessible(true);
        require((int) scaled.invoke(null, constructor.newInstance(4096, 4), 524288, 1.0D, false) == 4096,
                "overflowing int product must saturate at 4096, rather than wrap down to 1");
        require((int) scaled.invoke(null, constructor.newInstance(Integer.MAX_VALUE, 4), Integer.MAX_VALUE, 1.5D, false) == 4096,
                "API-provided extreme scales must saturate too");
        require((int) scaled.invoke(null, constructor.newInstance(10, 3), 220, 1.0D, false) == 22,
                "ordinary default-cargo rewards must stay unchanged");

        ActiveFreightOrder legacy = ActiveFreightOrder.fromLegacy(new CompoundTag());
        ResourceLocation nether = ResourceLocation.parse("minecraft:the_nether");
        require(legacy.orderDimension() == null, "a legacy order must not invent its world");
        require(legacy.maintenanceDimension(nether).equals(nether),
                "an unresolved order must still receive one expiration check, in its owner's scheduled world");
        CompoundTag persisted = legacy.save(null);
        persisted.putString("OrderDimension", "minecraft:overworld");
        ActiveFreightOrder restored = ActiveFreightOrder.load(persisted, null);
        require(restored.orderDimension().equals(ResourceLocation.parse("minecraft:overworld"))
                        && restored.maintenanceDimension(nether).equals(ResourceLocation.parse("minecraft:overworld")),
                "known world metadata must survive NBT and override the player's current world");
        testEmptySavedResourceIds(legacy);
        testPreparedRewards();
        testWorldScopedOrigins();
        testIntegration(args.length == 0 ? Path.of(".") : Path.of(args[0]));
        Method notification = FreightLifecycleEvents.class.getDeclaredMethod("notifySafely", Runnable.class);
        notification.setAccessible(true);
        AtomicInteger calls = new AtomicInteger();
        notification.invoke(null, (Runnable) () -> { throw new IllegalStateException("intentional failing extension listener"); });
        notification.invoke(null, (Runnable) calls::incrementAndGet);
        require(calls.get() == 1, "a failing listener must not prevent subsequent business notifications");
        System.out.println("Audit safety regression passed: null-player item use, overflow saturation, legacy maintenance and extension exception isolation.");
    }
    private static void testEmptySavedResourceIds(ActiveFreightOrder legacy) {
        CompoundTag saved = legacy.save(null);
        saved.putInt("SkippedRewards", 7); // Network test does not require configured reward pools.
        for (String invalid : List.of("", "minecraft:", "example:")) {
            if (!invalid.isEmpty()) saved.putString("OrderDimension", invalid);
            ActiveFreightOrder restored = ActiveFreightOrder.load(saved, null);
            require(restored.orderDimension() == null && !restored.save(null).contains("OrderDimension"),
                    "missing or empty-path dimensions must retain legacy behavior after reloading");
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY,
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            try {
                restored.write(buffer);
                require(ActiveFreightOrder.read(buffer).orderDimension() == null && !buffer.isReadable(),
                        "the legacy empty dimension sentinel must round trip over the network as absent");
            } finally {
                buffer.release();
            }
        }

        CompoundTag animal = new CompoundTag();
        new AnimalOrderRequirement(ResourceLocation.withDefaultNamespace("pig"), 1, false, 1, 1, 1).save(animal);
        require(AnimalOrderRequirement.load(animal) != null, "an existing valid animal order must still load");
        var requirement = animal.getCompound("AnimalRequirement");
        requirement.remove("Species");
        require(AnimalOrderRequirement.load(animal) == null, "missing species must not produce a fake entity ID");
        requirement.putString("Species", "minecraft:");
        require(AnimalOrderRequirement.load(animal) == null, "an already persisted empty-path species must be rejected");
    }

    private static void testPreparedRewards() throws Exception {
        var fail = new java.util.concurrent.atomic.AtomicBoolean(true);
        RewardServices.stacks().register(new RewardStackCustomizer() {
            public String id() { return "test:delivery_failure"; }
            public boolean supports(ResourceLocation item) { return item.toString().equals("minecraft:dirt"); }
            public ItemStack customize(ResourceLocation item, ItemStack stack, RewardStackContext context) {
                if (fail.get()) throw new IllegalStateException("intentional reward construction failure");
                return stack;
            }
        });
        Method prepare = DispatchStationBlock.class.getDeclaredMethod("prepareRewardStacks", List.class, double.class,
                long.class, RegistryAccess.class);
        prepare.setAccessible(true);
        RegistryAccess registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var rewards = List.of(new FreightRewards.RewardAmount("minecraft:apple", 5),
                new FreightRewards.RewardAmount("minecraft:dirt", 2));
        try {
            prepare.invoke(null, rewards, 1.0D, 7L, registries);
            throw new AssertionError("failed second reward must reject the whole preparation");
        } catch (InvocationTargetException expected) {
            require(expected.getCause() instanceof IllegalStateException, "reward construction failure must propagate to the preflight guard");
        }
        fail.set(false);
        List<?> prepared = (List<?>) prepare.invoke(null, rewards, 1.0D, 7L, registries);
        require(prepared.size() == 2 && ((ItemStack) prepared.get(0)).getCount() == 5
                        && ((ItemStack) prepared.get(1)).getCount() == 2,
                "retrying a fixed extension must produce the complete original reward, not a partial reward");
    }

    private static void testWorldScopedOrigins() {
        CompoundTag saved = new CompoundTag();
        ListTag orders = new ListTag();
        for (String dimension : List.of("minecraft:overworld", "minecraft:the_nether")) {
            CompoundTag order = new CompoundTag();
            order.putInt("SourceX", dimension.endsWith("overworld") ? 10 : 20);
            order.putInt("SourceY", 64);
            order.putInt("SourceZ", 0);
            order.putString("OrderDimension", dimension);
            orders.add(order);
        }
        saved.put(DispatchStationBlock.ACTIVE_ORDERS, orders);
        var origins = ReturnOrderOrigins.fromPersistentData(saved, ResourceLocation.parse("minecraft:the_nether"));
        require(origins.matches(new BlockPos(20, 64, 0)) && !origins.matches(new BlockPos(10, 64, 0)),
                "return markers must not mix station coordinates from different worlds");
        orders.getCompound(0).putString("OrderDimension", "minecraft:");
        require(ReturnOrderOrigins.fromPersistentData(saved, ResourceLocation.parse("minecraft:the_nether"))
                        .matches(new BlockPos(10, 64, 0)),
                "a legacy origin with the bogus empty dimension must behave like absent metadata");
    }

    private static void testIntegration(Path root) throws Exception {
        Path pkg = root.resolve("src/main/java/cn/blockforge/generated/createareofreight");
        String wild = Files.readString(pkg.resolve("block/DispatchStationBlock.java"));
        String player = Files.readString(pkg.resolve("block/PlayerDispatchStationBlock.java"));
        String physical = Files.readString(pkg.resolve("application/cargo/PhysicalCargoService.java"));
        for (String method : List.of("submitOrderAtDestination", "submitAtPlatform")) {
            String body = player.substring(player.indexOf("public static boolean " + method + "("));
            require(body.indexOf("tryPrepareDelivery(") < body.indexOf("removeCargoForDelivery("),
                    method + " must prepare rewards before physical removal");
        }
        String deliver = wild.substring(wild.indexOf("public static boolean deliverActiveOrder("));
        require(deliver.indexOf("tryPrepareDelivery(") < deliver.indexOf("PHYSICAL_CARGO.remove(")
                        && deliver.contains("if (prepared == null) return false;"),
                "failed wild delivery preparation must leave the order and cargo untouched");
        require(wild.contains("order.maintenanceDimension(player.serverLevel().dimension().location())")
                        && physical.contains("for (ServerLevel candidate : level.getServer().getAllLevels())")
                        && physical.contains("unavailable ? RemovalResult.UNLOADED : RemovalResult.NOT_FOUND"),
                "legacy expiration must search UUIDs across worlds and retain unconfirmed cargo");
        String tick = Files.readString(pkg.resolve("GeneratedMod.java"));
        int playerTick = tick.indexOf("StationServices.data().playerStations(level).tick(level);");
        int overworldGuard = tick.indexOf("if (!level.dimension().equals(Level.OVERWORLD)) return;", playerTick);
        require(playerTick >= 0 && overworldGuard > playerTick,
                "player stations must tick in all dimensions while wild discovery remains guarded");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
