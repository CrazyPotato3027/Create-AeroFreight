// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterBlockEntity;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterEntries.KeyboardEntry;
import dev.simulated_team.simulated.content.linked_typewriter.LinkedTypewriterMenuImpl;
import dev.simulated_team.simulated.index.SimBlockEntityTypes;
import dev.simulated_team.simulated.index.SimBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

import java.util.List;

public final class PrivateTypewriterMenu extends LinkedTypewriterMenuImpl {
    private final PrivateRedstoneEntity writer;

    public PrivateTypewriterMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        super(PrivateRedstone.TYPEWRITER_MENU.get(), id, inventory, buffer);
        writer = null;
    }

    private PrivateTypewriterMenu(int id, Inventory inventory, PrivateRedstoneEntity writer,
                                  LinkedTypewriterBlockEntity preview) {
        super(PrivateRedstone.TYPEWRITER_MENU.get(), id, inventory, preview);
        this.writer = writer;
    }

    public static void open(ServerPlayer player, PrivateRedstoneEntity writer) {
        List<KeyboardEntry> entries = writer.bindings().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
                .map(e -> KeyboardEntry.createFromCodec(e.getValue().first(), e.getValue().second(), e.getKey())).toList();
        // An off-world block entity supplies the upstream UI's key editor without registering a public link.
        player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
                new PrivateTypewriterMenu(id, inventory, writer, preview(writer.getBlockPos(), entries)),
                writer.getBlockState().getBlock().getName()), buffer -> {
            buffer.writeBlockPos(writer.getBlockPos());
            PrivateRedstone.TYPEWRITER_KEYS_CODEC.encode(buffer, entries);
        });
    }

    private static LinkedTypewriterBlockEntity preview(BlockPos pos, List<KeyboardEntry> entries) {
        var preview = new LinkedTypewriterBlockEntity(SimBlockEntityTypes.LINKED_TYPEWRITER.get(), pos,
                SimBlocks.LINKED_TYPEWRITER.getDefaultState());
        for (KeyboardEntry entry : entries) preview.getTypewriterEntries().setKey(entry.getGLFWKeyCode(), entry);
        return preview;
    }

    @Override protected LinkedTypewriterBlockEntity createOnClient(RegistryFriendlyByteBuf buffer) {
        return preview(buffer.readBlockPos(), PrivateRedstone.TYPEWRITER_KEYS_CODEC.decode(buffer));
    }

    public void save(ServerPlayer player, List<KeyboardEntry> entries) {
        if (stillValid(player) && writer != null) writer.replaceBindings(entries);
    }

    @Override public boolean stillValid(Player player) {
        return !(player instanceof ServerPlayer server) || writer != null && writer.accessible(server);
    }
}
