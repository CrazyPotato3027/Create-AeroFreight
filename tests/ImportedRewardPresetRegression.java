// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.api.reward.*;
import cn.blockforge.generated.createareofreight.application.reward.DefaultRewardStackPresetRegistry;
import cn.blockforge.generated.createareofreight.bootstrap.RewardServices;
import cn.blockforge.generated.createareofreight.infrastructure.config.RewardPresetFileConfig;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.DefaultRewardStackFactory;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.StoredRewardStackPreset;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** Runs actual ItemStack serialization and reward construction with preserved and removed components. */
public final class ImportedRewardPresetRegression {
    public static void main(String[] args) throws Exception {
        // Patched vanilla bootstrap consults NeoForge's discovered-mod list for feature flags.
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(),
                java.util.List.of(), java.util.List.of(), java.util.Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        RegistryAccess access = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        ResourceLocation id = ResourceLocation.parse("create_aerofreight:imported/test_blade");
        ItemStack hand = new ItemStack(Items.DIAMOND_SWORD, 3);
        hand.set(DataComponents.CUSTOM_NAME, Component.literal("调度员佩剑"));
        hand.set(DataComponents.DAMAGE, 17);
        CompoundTag custom = new CompoundTag();
        custom.putString("rank", "dispatcher");
        custom.putInt("ticket", 42);
        hand.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
        hand.remove(DataComponents.ATTRIBUTE_MODIFIERS);
        ItemStack before = hand.copy();
        String serialized = RewardPresetFileConfig.serialize(id, "佩剑预设", hand, access);
        require(hand.getCount() == 3 && ItemStack.isSameItemSameComponents(hand, before),
                "capturing a preset must not consume or modify the held stack");
        StoredRewardStackPreset decoded = RewardPresetFileConfig.parse(serialized, access);
        var broken = net.minecraft.nbt.TagParser.parseTag(serialized);
        broken.remove("preset");
        expectInvalid(() -> RewardPresetFileConfig.parse(broken.toString(), access));
        broken.putString("preset", "minecraft:");
        expectInvalid(() -> RewardPresetFileConfig.parse(broken.toString(), access));
        var registry = new DefaultRewardStackPresetRegistry();
        registry.replaceFilePresets(Map.of(id, decoded));
        var factory = new DefaultRewardStackFactory(registry);
        AtomicInteger customized = new AtomicInteger();
        factory.register(new RewardStackCustomizer() {
            @Override public String id() { return "test:rewrite"; }
            @Override public boolean supports(ResourceLocation item) { return true; }
            @Override public ItemStack customize(ResourceLocation item, ItemStack stack, RewardStackContext context) {
                customized.incrementAndGet();
                stack.set(DataComponents.CUSTOM_NAME, Component.literal("overwritten"));
                return stack;
            }
        });
        ItemStack preview = factory.preview("minecraft:diamond_sword", id.toString(), 1, 9L, access);
        require(ItemStack.isSameItemSameComponents(preview, hand) && preview.getCount() == 1,
                "preview must retain custom name, damage, custom data and removed default components");
        var delivery = factory.delivery("minecraft:diamond_sword", id.toString(), 3, 9L, access);
        require(delivery.size() == 3 && delivery.stream().allMatch(stack ->
                        stack.getCount() == 1 && ItemStack.isSameItemSameComponents(stack, hand)),
                "delivery must use reward quantities and the imported item's actual maximum stack size");
        require(customized.get() == 0, "imported finished items must bypass random or third-party customizers");
        preview.set(DataComponents.CUSTOM_NAME, Component.literal("mutated preview"));
        require(ItemStack.isSameItemSameComponents(factory.preview("minecraft:diamond_sword", id.toString(), 1, 0L, access), hand),
                "changing a preview must not change the immutable template");
        ResourceLocation apiId = ResourceLocation.parse("test:api");
        registry.register(new RewardStackPreset() {
            @Override public ResourceLocation id() { return apiId; }
            @Override public ResourceLocation itemId() { return ResourceLocation.parse("minecraft:diamond_sword"); }
            @Override public ItemStack apply(ItemStack stack, RewardStackContext context) { return stack; }
        });
        factory.preview("minecraft:diamond_sword", apiId.toString(), 1, 0L, access);
        require(customized.get() == 1, "existing API presets must retain their customization chain");
        registry.replaceFilePresets(Map.of());
        require(registry.find(id).isEmpty() && registry.find(apiId).isPresent(),
                "reloading file presets must not erase API presets");

        Path root = Path.of(args[0]);
        Files.createDirectories(root.resolve(".tmp"));
        Path directory = Files.createTempDirectory(root.resolve(".tmp"), "imported-preset-test-");
        try {
            Path file = directory.resolve("blade.snbt");
            Files.writeString(file, serialized);
            RewardPresetFileConfig.Prepared prepared = RewardPresetFileConfig.prepare(directory, access);
            RewardPresetFileConfig.apply(prepared);
            require(RewardServices.presets().find(id).isPresent(), "a valid file must become available after applying the prepared snapshot");
            Files.writeString(file, "{preset:'create_aerofreight:imported/test_blade',stack:{id:'missing:item',count:1}}");
            try {
                RewardPresetFileConfig.prepare(directory, access);
                throw new AssertionError("unknown item was accepted");
            } catch (IllegalArgumentException expected) {
                require(expected.getMessage().contains("blade.snbt"), "invalid file error must name the exact file");
            }
            require(RewardServices.presets().find(id).isPresent(), "failed reload must retain the previous live preset");
            Files.writeString(file, serialized);
            Files.writeString(directory.resolve("duplicate.snbt"), serialized);
            expectInvalid(() -> RewardPresetFileConfig.prepare(directory, access));
        } finally {
            RewardPresetFileConfig.stop();
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        ItemStack oversized = hand.copy();
        CompoundTag huge = new CompoundTag();
        huge.putString("data", "x".repeat(70_000));
        oversized.set(DataComponents.CUSTOM_DATA, CustomData.of(huge));
        expectInvalid(() -> RewardPresetFileConfig.serialize(id, "too large", oversized, access));
        ItemStack transientStack = hand.copy();
        var transientComponent = net.minecraft.core.component.DataComponentType.<String>builder()
                .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8).build();
        transientStack.set(transientComponent, "not-persistent");
        expectInvalid(() -> RewardPresetFileConfig.serialize(id, "transient", transientStack, access));

        exercisePresetManagement(root, access, hand);
        exercisePresetListScrolling();
        String base = "src/main/java/cn/blockforge/generated/createareofreight/";
        String service = Files.readString(root.resolve(base + "admin/RewardPresetEditorService.java"));
        String screen = Files.readString(root.resolve(base + "client/AdminOrderEditorScreen.java"));
        String page = Files.readString(root.resolve(base + "client/editor/RewardPresetEditorPage.java"));
        require(service.contains("player.getMainHandItem()") && service.contains("menu.containerId != containerId")
                        && service.contains("player.hasPermissions(2)"),
                "preset operations must authenticate the administrator menu and import the server-side hand");
        require(!screen.contains("admin_editor.import_hand") && page.contains("\"import_hand\""),
                "main-hand import must only be available on the dedicated preset page");
        require(screen.contains("if (isRewardPresetPage()) return super.mouseClicked")
                        && screen.contains("AdminEditorTabs.rewardPages()"),
                "preset page must have its own navigation and suppress the normal reward-list click handling");
        System.out.println("Imported reward preset regression checks passed.");
    }

    private static void exercisePresetListScrolling() {
        var entries = new java.util.ArrayList<cn.blockforge.generated.createareofreight.client.editor.RewardPresetListWidget.Entry>();
        for (int i = 0; i < 20; i++) entries.add(new cn.blockforge.generated.createareofreight.client.editor.RewardPresetListWidget.Entry(
                "test:item_" + i, "Item " + i, new ItemStack(Items.DIAMOND), false));
        var selected = new java.util.concurrent.atomic.AtomicReference<String>();
        var offset = new java.util.concurrent.atomic.AtomicInteger();
        var list = new cn.blockforge.generated.createareofreight.client.editor.RewardPresetListWidget(
                null, 13, 92, 226, 213, entries, "test:item_0", 0, selected::set, offset::set);
        require(list.mouseScrolled(40, 100, 0, -1) && offset.get() == 1,
                "scrolling must advance exactly one visible row");
        list.onClick(40, 100);
        require(selected.get().equals("test:item_1"), "selection must resolve the item after the current scroll offset");
        list.onClick(237, 304);
        require(offset.get() == 12, "clicking the bottom scrollbar track must reach the final visible window");
        list.onRelease(237, 304);
        list.onClick(40, 92 + 7 * 24 + 8);
        require(selected.get().equals("test:item_19"), "the last entry must remain selectable without pagination");
        require(!list.hoveredIcon(20, 92 + 7 * 24 + 8).isEmpty() && list.hoveredIcon(45, 100).isEmpty(),
                "tooltips must hit only the currently visible item icon, excluding adjacent text");
        list.filter(entries.subList(0, 2));
        require(offset.get() == 0 && !list.mouseScrolled(0, 0, 0, -1),
                "filtering must clamp the offset and scrolling outside the widget must be ignored");
    }

    private static void exercisePresetManagement(Path root, RegistryAccess access, ItemStack hand) throws Exception {
        var empty = new cn.blockforge.generated.createareofreight.infrastructure.config.RewardPoolFileConfig.Snapshot(
                java.util.List.of(), java.util.List.of(), Map.of(), Map.of(), Map.of(), 0);
        Path directory = Files.createTempDirectory(root.resolve(".tmp"), "preset-editor-test-");
        try {
            String id = cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.mutate(
                    directory, access, empty, "import", "", "", "", "{malicious-client-data}", hand);
            ResourceLocation key = ResourceLocation.parse(id);
            var docs = cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.documents(directory, access);
            require(docs.size() == 1 && hand.getCount() == 3, "import must persist one reusable preset without consuming the hand");
            var document = docs.get(key);
            String original = document.contents();
            String hash = cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.fingerprint(original);
            CompoundTag edited = (CompoundTag) hand.copyWithCount(1).save(access);
            edited.getCompound("components").putInt("minecraft:damage", 7);
            cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.mutate(directory, access, empty,
                    "save", id, hash, "Updated blade", edited.toString(), ItemStack.EMPTY);
            String saved = Files.readString(document.file());
            require(!original.equals(saved), "editing a preset must replace its stored document");
            var restored = RewardPresetFileConfig.parse(saved, access).apply(new ItemStack(Items.DIAMOND_SWORD), new RewardStackContext(access, 0, 0, key));
            require(restored.getDamageValue() == 7 && restored.getHoverName().getString().equals(hand.getHoverName().getString()),
                    "component edits must take effect without replacing the item's custom name by the management label");
            expectInvalid(() -> cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.mutate(
                    directory, access, empty, "save", id, hash, "Stale edit", edited.toString(), ItemStack.EMPTY));
            String currentHash = cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.fingerprint(saved);
            var entry = new RewardEntry("minecraft:diamond_sword", 1, 1, false, 0, id);
            var referenced = new cn.blockforge.generated.createareofreight.infrastructure.config.RewardPoolFileConfig.Snapshot(
                    java.util.List.of(), java.util.List.of(entry), Map.of(), Map.of(), Map.of(), 1);
            expectInvalid(() -> cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.mutate(
                    directory, access, referenced, "delete", id, currentHash, "", "", ItemStack.EMPTY));
            expectInvalid(() -> cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.mutate(
                    directory, access, referenced, "save", id, currentHash, "Wrong item", "{id:'minecraft:apple',count:1}", ItemStack.EMPTY));
            expectInvalid(() -> cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.mutate(
                    directory, access, empty, "save", id, currentHash, "Bad component", "{id:'minecraft:diamond_sword',count:1,components:{'minecraft:damage':'invalid'}}", ItemStack.EMPTY));
            require(Files.readString(document.file()).equals(saved) && RewardServices.presets().find(key).isPresent(),
                    "invalid edits and referenced deletions must preserve the file and active registry");
            var snapshot = cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.snapshot(directory, access);
            require(snapshot.getList("presets", 10).getCompound(0).getString("name").equals("Updated blade"),
                    "preset browsing must reflect the persisted management label");
            cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.mutate(directory, access, empty,
                    "delete", id, currentHash, "", "", ItemStack.EMPTY);
            require(!Files.exists(document.file()) && RewardServices.presets().find(key).isEmpty(),
                    "deleting an unreferenced preset must remove both the file and active definition");
            try (var backups = Files.list(directory.resolve("backups"))) {
                require(backups.count() == 2, "edits and deletions must preserve recoverable backups");
            }
            expectInvalid(() -> cn.blockforge.generated.createareofreight.admin.RewardPresetEditorService.mutate(
                    directory, access, empty, "import", "", "", "", "", ItemStack.EMPTY));
        } finally {
            RewardPresetFileConfig.stop();
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    private interface ThrowingAction { void run() throws Exception; }
    private static void expectInvalid(ThrowingAction action) throws Exception {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("invalid preset accepted");
    }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
