// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.registry;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneBlock;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneEntity;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneMenu;
import cn.blockforge.generated.createareofreight.block.PrivateControllerMenu;
import cn.blockforge.generated.createareofreight.block.PrivateControllerLecternBlock;
import cn.blockforge.generated.createareofreight.block.PrivateControllerLecternEntity;
import cn.blockforge.generated.createareofreight.block.PrivateTypewriterMenu;
import cn.blockforge.generated.createareofreight.item.PrivateControllerItem;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterEntries.KeyboardEntry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.function.Supplier;
import java.util.List;

public final class PrivateRedstone {
    public static final String TERMINAL_ID = "private_redstone_link";
    public static final String CONTROLLER_ID = "private_redstone_controller";
    public static final String TYPEWRITER_ID = "private_redstone_typewriter";
    public static final String DIRECTIONAL_ID = "private_directional_redstone_receiver";
    public static final String MODULATING_ID = "private_modulating_redstone_receiver";
    public static final String LECTERN_ID = "private_controller_lectern";

    public enum Device { TERMINAL, TYPEWRITER, DIRECTIONAL, MODULATING }

    public static final DeferredHolder<Block, PrivateRedstoneBlock> TERMINAL = block(TERMINAL_ID, Device.TERMINAL);
    public static final DeferredHolder<Block, PrivateRedstoneBlock> TYPEWRITER = block(TYPEWRITER_ID, Device.TYPEWRITER);
    public static final DeferredHolder<Block, PrivateRedstoneBlock> DIRECTIONAL = block(DIRECTIONAL_ID, Device.DIRECTIONAL);
    public static final DeferredHolder<Block, PrivateRedstoneBlock> MODULATING = block(MODULATING_ID, Device.MODULATING);
    public static final DeferredItem<BlockItem> TERMINAL_ITEM = item(TERMINAL_ID, TERMINAL);
    public static final DeferredItem<BlockItem> TYPEWRITER_ITEM = item(TYPEWRITER_ID, TYPEWRITER);
    public static final DeferredItem<BlockItem> DIRECTIONAL_ITEM = item(DIRECTIONAL_ID, DIRECTIONAL);
    public static final DeferredItem<BlockItem> MODULATING_ITEM = item(MODULATING_ID, MODULATING);
    public static final DeferredItem<PrivateControllerItem> CONTROLLER =
            GeneratedMod.ITEMS.register(CONTROLLER_ID, () -> new PrivateControllerItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Block, PrivateControllerLecternBlock> LECTERN =
            GeneratedMod.BLOCKS.register(LECTERN_ID, () ->
                    new PrivateControllerLecternBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PrivateControllerLecternEntity>> LECTERN_ENTITY =
            GeneratedMod.BLOCK_ENTITY_TYPES.register(LECTERN_ID, () ->
                    BlockEntityType.Builder.of(PrivateControllerLecternEntity::new, LECTERN.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PrivateRedstoneEntity>> ENTITY =
            GeneratedMod.BLOCK_ENTITY_TYPES.register("private_redstone", () -> BlockEntityType.Builder.of(
                    PrivateRedstoneEntity::new, TERMINAL.get(), TYPEWRITER.get(), DIRECTIONAL.get(), MODULATING.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<PrivateRedstoneMenu>> MENU =
            GeneratedMod.MENUS.register("private_redstone", () -> IMenuTypeExtension.create(PrivateRedstoneMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<PrivateControllerMenu>> CONTROLLER_MENU =
            GeneratedMod.MENUS.register("private_controller", () -> IMenuTypeExtension.create(PrivateControllerMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<PrivateTypewriterMenu>> TYPEWRITER_MENU =
            GeneratedMod.MENUS.register("private_typewriter", () -> IMenuTypeExtension.create(PrivateTypewriterMenu::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, List<KeyboardEntry>> TYPEWRITER_KEYS_CODEC =
            KeyboardEntry.STREAM_CODEC.apply(ByteBufCodecs.list(PrivateRedstoneEntity.MAX_KEY - 31));

    private PrivateRedstone() {}

    public static void initialize() {
        // Loading this class adds the device registrations before the shared registers are attached.
    }

    private static DeferredHolder<Block, PrivateRedstoneBlock> block(String id, Device device) {
        return GeneratedMod.BLOCKS.register(id, () -> new PrivateRedstoneBlock(device,
                BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.WOOD).noOcclusion()));
    }

    private static DeferredItem<BlockItem> item(String id, Supplier<? extends Block> block) {
        return GeneratedMod.ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
    }

}
