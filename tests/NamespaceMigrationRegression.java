// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.nio.file.*;
import java.util.*;

/** Tests real registry codecs, Voxy-style block-state decode, external NBT and recoverable file migration. */
public final class NamespaceMigrationRegression {
    public static void main(String[] args) throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
        var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
        var event = new net.neoforged.neoforge.event.RegisterCommandsEvent(dispatcher,
                net.minecraft.commands.Commands.CommandSelection.ALL,
                net.minecraft.commands.CommandBuildContext.simple(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY),
                        net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
        var registerCommands = cn.blockforge.generated.createareofreight.infrastructure.neoforge.ServerEvents.class
                .getDeclaredMethod("onRegisterCommands", net.neoforged.neoforge.event.RegisterCommandsEvent.class);
        registerCommands.setAccessible(true); registerCommands.invoke(null, event);
        var commandRoot = dispatcher.getRoot().getChild("create_aerofreight");
        require(commandRoot != null && commandRoot.getChild("editor") != null && commandRoot.getChild("reload_config") != null,
                "new command root must expose the actual editor and reload handlers");
        require(dispatcher.getRoot().getChild("create_areofreight") == null,
                "legacy command spelling must not be registered");
        ResourceLocation old = ResourceLocation.parse("create_areofreight:freight_platform");
        ResourceLocation current = ResourceLocation.parse("create_aerofreight:freight_platform");
        var key = ResourceKey.<String>createRegistryKey(ResourceLocation.parse("test:migration"));
        var registry = new MappedRegistry<String>(key, Lifecycle.stable());
        Registry.register(registry, current, "platform");
        NamespaceMigration.aliases(registry); NamespaceMigration.aliases(registry); registry.freeze();
        require(registry.get(old).equals("platform"), "old ID must resolve to the new object");
        String saved = registry.byNameCodec().encodeStart(com.mojang.serialization.JsonOps.INSTANCE,
                registry.get(old)).getOrThrow().getAsString();
        require(saved.equals(current.toString()), "saving an aliased entry must write the new ID");
        // Exercise the exact BlockState codec family used by Voxy; target a vanilla block in this standalone fixture.
        BuiltInRegistries.BLOCK.addAlias(current, ResourceLocation.parse("minecraft:stone"));
        BuiltInRegistries.BLOCK.addAlias(old, current);
        CompoundTag state = new CompoundTag(); state.putString("Name", old.toString());
        require(BlockState.CODEC.parse(NbtOps.INSTANCE, state).getOrThrow().is(Blocks.STONE),
                "a Voxy-style block-state lookup must accept the old namespace");
        BuiltInRegistries.ITEM.addAlias(ResourceLocation.parse("create_areofreight:freight_compass"), ResourceLocation.parse("minecraft:compass"));
        BuiltInRegistries.DATA_COMPONENT_TYPE.addAlias(ResourceLocation.parse("create_areofreight:test_component"), ResourceLocation.parse("minecraft:custom_data"));
        CompoundTag item = new CompoundTag(); item.putString("id", "create_areofreight:freight_compass"); item.putInt("count", 1);
        CompoundTag components = new CompoundTag(), dataComponent = new CompoundTag(); dataComponent.putInt("preserved", 73);
        components.put("create_areofreight:test_component", dataComponent); item.put("components", components);
        require(!net.minecraft.world.item.ItemStack.parse(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), item).isEmpty(),
                "old inventory item IDs must decode without disappearing");
        var parsedStack = net.minecraft.world.item.ItemStack.parse(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), item).orElseThrow();
        require(parsedStack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().getInt("preserved") == 73,
                "old component IDs must retain their payload");
        Path root = Files.createTempDirectory("aerofreight-namespace-test-");
        try {
            CompoundTag blueprint = new CompoundTag();
            ListTag size = new ListTag(); for (int n : new int[]{1, 1, 1}) size.add(IntTag.valueOf(n)); blueprint.put("size", size);
            ListTag palette = new ListTag(); palette.add(state); blueprint.put("palette", palette);
            CompoundTag block = new CompoundTag(); block.putInt("state", 0);
            ListTag pos = new ListTag(); for (int n : new int[]{0, 0, 0}) pos.add(IntTag.valueOf(n)); block.put("pos", pos);
            ListTag blocks = new ListTag(); blocks.add(block); blueprint.put("blocks", blocks);
            Path nbt = root.resolve("legacy-cargo.nbt"); NbtIo.writeCompressed(blueprint, nbt);
            var loaded = cn.blockforge.generated.createareofreight.infrastructure.minecraft.ExternalNbtTemplate.load(nbt, BuiltInRegistries.BLOCK.asLookup());
            require(loaded.metadata().freightPlatforms().size() == 1 && loaded.metadata().occupied().size() == 1,
                    "legacy cargo/station NBT must keep platform metadata and load through StructureTemplate");
            Path config = root.resolve("config/orders"); Files.createDirectories(config);
            Path legacy = config.resolve("create_areofreight-normal.toml");
            String original = "orders = [\"custom|cargo=Custom\"]\n# Custom /create_areofreight text must stay untouched\n";
            Files.writeString(legacy, original);
            NamespaceMigration.migrateConfig(root.resolve("config"));
            Path renamed = config.resolve("create_aerofreight-normal.toml");
            require(Files.readString(renamed).equals(original) && !Files.exists(legacy), "config values and comments must be preserved byte-for-byte");
            require(Files.exists(root.resolve("config/migration-backups/namespace-v1/orders/create_areofreight-normal.toml")), "old config backup must exist");
            NamespaceMigration.migrateConfig(root.resolve("config"));
            require(Files.readString(renamed).equals(original), "repeated migration must be harmless");
            Files.writeString(legacy, "orders=[]\n");
            NamespaceMigration.migrateConfig(root.resolve("config"));
            require(Files.readString(renamed).equals(original) && Files.exists(legacy), "conflicts must not overwrite either version");
            Path data = root.resolve("world/data"); Files.createDirectories(data);
            UUID uuid = UUID.randomUUID(); CompoundTag payload = new CompoundTag(); payload.putUUID("CargoUUID", uuid); payload.putLong("LikeCount", 19);
            CompoundTag file = new CompoundTag(); file.put("data", payload);
            Path oldData = data.resolve("create_areofreight_cargo_index.dat"); NbtIo.writeCompressed(file, oldData);
            NamespaceMigration.migrateWorld(root.resolve("world"));
            Path newData = data.resolve("create_aerofreight_cargo_index.dat");
            require(Files.mismatch(oldData, newData) == -1 && NbtIo.readCompressed(newData, NbtAccounter.unlimitedHeap()).getCompound("data").getUUID("CargoUUID").equals(uuid), "SavedData migration must preserve exact UUIDs and data");
            payload.putLong("LikeCount", 20); NbtIo.writeCompressed(file, newData);
            NamespaceMigration.migrateWorld(root.resolve("world"));
            require(NbtIo.readCompressed(newData, NbtAccounter.unlimitedHeap()).getCompound("data").getLong("LikeCount") == 20, "old data must never overwrite subsequent saves");
        } finally {
            try (var paths = Files.walk(root)) { for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path); }
        }
        System.out.println("Namespace migration passed: canonical saves, block/item codecs, config backup/conflicts and SavedData UUID preservation.");
    }
    static void require(boolean value, String reason) { if (!value) throw new AssertionError(reason); }
}
