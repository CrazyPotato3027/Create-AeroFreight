// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneEntity;
import cn.blockforge.generated.createareofreight.block.PrivateControllerLecternEntity;
import cn.blockforge.generated.createareofreight.block.PrivateRedstoneMenu;
import cn.blockforge.generated.createareofreight.block.PrivateTypewriterMenu;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstoneNetwork.Channel;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.PrivateRedstoneNetwork.Transmission;
import cn.blockforge.generated.createareofreight.item.PrivateControllerItem;
import cn.blockforge.generated.createareofreight.registry.PrivateRedstone;
import io.netty.buffer.ByteBuf;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterEntries.KeyboardEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.Consumer;

public final class PrivateRedstonePackets {
    private static final Map<ServerPlayer, Remote> REMOTES = new IdentityHashMap<>();
    private static final Map<ServerPlayer, PrivateControllerLecternEntity> LECTERNS = new IdentityHashMap<>();
    private static final Map<ServerPlayer, PrivateRedstoneEntity> TYPERS = new IdentityHashMap<>();
    private static Consumer<TypewriterMode> clientMode = ignored -> {};
    private static Consumer<LecternMode> clientLecternMode = ignored -> {};

    private PrivateRedstonePackets() {}

    public static void register(IEventBus modBus, IEventBus events) {
        modBus.addListener(PrivateRedstonePackets::payloads);
        events.addListener(PrivateRedstonePackets::tick);
        events.addListener(PrivateRedstoneNetwork::unload);
        events.addListener(PrivateRedstonePackets::logout);
        events.addListener(PrivateRedstonePackets::changedDimension);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("private-redstone-3")
                .playToServer(ControllerInput.TYPE, ControllerInput.CODEC, (packet, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player && !LECTERNS.containsKey(player)) {
                        InteractionHand hand = packet.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                        input(player, packet.buttons(), hand, player.getItemInHand(hand), null);
                    }
                })
                .playToServer(LecternInput.TYPE, LecternInput.CODEC, (packet, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        PrivateControllerLecternEntity lectern = LECTERNS.get(player);
                        if (lectern == null || !lectern.getBlockPos().equals(packet.pos())) return;
                        if (packet.buttons() == LecternInput.STOP || !lectern.canOperate(player)) lectern.stopUse();
                        else if (packet.buttons() == LecternInput.DISMOUNT) {
                            if (player.mayBuild() && player.serverLevel().mayInteract(player, packet.pos())) {
                                PrivateRedstone.LECTERN.get().dismount(player.serverLevel(), packet.pos());
                            }
                        } else input(player, packet.buttons(), null, lectern.controller(), lectern);
                    }
                })
                .playToServer(TypewriterInput.TYPE, TypewriterInput.CODEC, (packet, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        PrivateRedstoneEntity writer = TYPERS.get(player);
                        if (writer != null && writer.getBlockPos().equals(packet.pos())) {
                            if (packet.key() == -1) writer.stopUse();
                            else writer.key(player, packet.key(), packet.down());
                        }
                    }
                })
                .playToServer(MenuEdit.TYPE, MenuEdit.CODEC, (packet, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player && player.containerMenu instanceof PrivateRedstoneMenu menu
                            && menu.containerId == packet.container() && packet.action() == 1) menu.edit(player, packet.first(), packet.second());
                })
                .playToServer(CopyController.TYPE, CopyController.CODEC, (packet, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player) copyController(player, packet);
                })
                .playToServer(TypewriterKeys.TYPE, TypewriterKeys.CODEC, (packet, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer player && player.containerMenu instanceof PrivateTypewriterMenu menu
                            && menu.containerId == packet.container()) menu.save(player, packet.entries());
                })
                .playToClient(TypewriterMode.TYPE, TypewriterMode.CODEC, (packet, ctx) -> clientMode.accept(packet))
                .playToClient(LecternMode.TYPE, LecternMode.CODEC, (packet, ctx) -> clientLecternMode.accept(packet));
    }

    public static void setClientMode(Consumer<TypewriterMode> handler) { clientMode = handler; }
    public static void setClientLecternMode(Consumer<LecternMode> handler) { clientLecternMode = handler; }

    private static void copyController(ServerPlayer player, CopyController packet) {
        ItemStack stack = player.getItemInHand(packet.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!stack.is(PrivateRedstone.CONTROLLER.get()) || packet.keys().size() != PrivateControllerItem.BUTTONS) return;
        if (FreightRadioRuntime.loadedEntity(player.serverLevel(), packet.pos()) instanceof PrivateRedstoneEntity writer
                && writer.device() == PrivateRedstone.Device.TYPEWRITER && writer.accessible(player)) {
            writer.copyController(stack, packet.keys());
        }
    }

    public static void startTypewriter(ServerPlayer player, PrivateRedstoneEntity writer) {
        stopLectern(player);
        stopRemote(player);
        TYPERS.put(player, writer);
        PacketDistributor.sendToPlayer(player, new TypewriterMode(writer.getBlockPos(), true));
    }

    public static void endTypewriter(ServerPlayer player, PrivateRedstoneEntity writer) {
        if (TYPERS.remove(player, writer) && !player.hasDisconnected()) {
            PacketDistributor.sendToPlayer(player, new TypewriterMode(writer.getBlockPos(), false));
        }
    }

    public static void stopTypewriter(ServerPlayer player) {
        PrivateRedstoneEntity writer = TYPERS.get(player);
        if (writer != null) writer.stopUse();
    }

    public static void startLectern(ServerPlayer player, PrivateControllerLecternEntity lectern) {
        stopLectern(player);
        stopTypewriter(player);
        stopRemote(player);
        LECTERNS.put(player, lectern);
        PacketDistributor.sendToPlayer(player, new LecternMode(lectern.getBlockPos(), true));
    }

    public static void endLectern(ServerPlayer player, PrivateControllerLecternEntity lectern) {
        if (!LECTERNS.remove(player, lectern)) return;
        stopRemote(player);
        if (!player.hasDisconnected()) PacketDistributor.sendToPlayer(player, new LecternMode(lectern.getBlockPos(), false));
    }

    private static void stopLectern(ServerPlayer player) {
        PrivateControllerLecternEntity lectern = LECTERNS.get(player);
        if (lectern != null) lectern.stopUse();
    }

    private static void input(ServerPlayer player, int buttons, @Nullable InteractionHand hand, ItemStack stack,
                              @Nullable PrivateControllerLecternEntity lectern) {
        if (buttons < 0 || buttons >= 1 << PrivateControllerItem.BUTTONS) return;
        if (buttons == 0) {
            stopRemote(player);
            return;
        }
        if (!player.isAlive() || player.isSpectator() || !stack.is(PrivateRedstone.CONTROLLER.get()) || player.containerMenu != player.inventoryMenu
                || TYPERS.containsKey(player)) return;
        Remote remote = REMOTES.get(player);
        if (remote == null || remote.stack != stack || remote.level != player.serverLevel()) {
            stopRemote(player);
            remote = new Remote(player.serverLevel(), stack, hand, lectern);
            REMOTES.put(player, remote);
        }
        remote.deadline = remote.level.getGameTime() + 15;
        if (remote.mask != buttons) {
            remote.setMask(player, buttons);
            if (lectern != null) lectern.setButtons(buttons);
        }
    }

    private static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        // A detached operator can remove its session, so iterate over a snapshot of active lecterns.
        for (var player : List.copyOf(LECTERNS.keySet())) {
            var lectern = LECTERNS.get(player);
            if (lectern.getLevel() == level && !lectern.canOperate(player)) lectern.stopUse();
        }
        var iterator = REMOTES.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            ServerPlayer player = entry.getKey();
            Remote remote = entry.getValue();
            if (remote.level != level) continue;
            if (remote.deadline <= level.getGameTime() || !player.isAlive() || player.hasDisconnected()
                    || player.level() != level || remote.hand != null && player.getItemInHand(remote.hand) != remote.stack
                    || player.containerMenu != player.inventoryMenu) {
                remote.clear();
                iterator.remove();
            } else if (level.getGameTime() % 4 == 0) {
                Vec3 source = remote.sourcePoint(player);
                for (Transmission tx : remote.active) {
                    if (tx != null) PrivateRedstoneNetwork.update(level, tx, source, 15);
                }
            }
        }
        PrivateRedstoneNetwork.flush(level);
    }

    private static void stopRemote(ServerPlayer player) {
        Remote old = REMOTES.remove(player);
        if (old != null) old.clear();
    }

    private static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            stopLectern(player);
            stopRemote(player);
            stopTypewriter(player);
        }
    }

    private static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            stopLectern(player);
            stopRemote(player);
            stopTypewriter(player);
        }
    }

    private static final class Remote {
        final ServerLevel level;
        final ItemStack stack;
        final InteractionHand hand;
        final PrivateControllerLecternEntity lectern;
        final Transmission[] active = new Transmission[PrivateControllerItem.BUTTONS];
        long deadline;
        int mask;

        Remote(ServerLevel level, ItemStack stack, InteractionHand hand, PrivateControllerLecternEntity lectern) {
            this.level = level;
            this.stack = stack;
            this.hand = hand;
            this.lectern = lectern;
        }

        Vec3 sourcePoint(ServerPlayer player) { return lectern == null ? player.position() : lectern.worldCenter(); }

        void setMask(ServerPlayer player, int buttons) {
            var frequencies = PrivateControllerItem.frequencies(stack);
            Vec3 source = sourcePoint(player);
            for (int key = 0; key < active.length; key++) {
                if (((mask ^ buttons) & (1 << key)) == 0) continue;
                if (active[key] != null) {
                    PrivateRedstoneNetwork.remove(level, active[key]);
                    active[key] = null;
                } else if ((buttons & (1 << key)) != 0) {
                    ItemStack first = frequencies.getStackInSlot(key * 2);
                    ItemStack second = frequencies.getStackInSlot(key * 2 + 1);
                    active[key] = new Transmission(Channel.of(player.getUUID(), first, second), source, 15);
                    PrivateRedstoneNetwork.add(level, active[key]);
                }
            }
            mask = buttons;
        }

        void clear() {
            for (Transmission tx : active) if (tx != null) PrivateRedstoneNetwork.remove(level, tx);
            if (lectern != null) lectern.setButtons(0);
        }
    }

    private static <T extends CustomPacketPayload> Type<T> type(String path) {
        return new Type<>(ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, path));
    }

    public record ControllerInput(boolean offHand, int buttons) implements CustomPacketPayload {
        public static final Type<ControllerInput> TYPE = PrivateRedstonePackets.type("private_controller_input");
        public static final StreamCodec<ByteBuf, ControllerInput> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL,
                ControllerInput::offHand, ByteBufCodecs.VAR_INT, ControllerInput::buttons, ControllerInput::new);
        @Override public Type<ControllerInput> type() { return TYPE; }
    }

    public record LecternInput(BlockPos pos, int buttons) implements CustomPacketPayload {
        public static final int STOP = -1;
        public static final int DISMOUNT = -2;
        public static final Type<LecternInput> TYPE = PrivateRedstonePackets.type("private_lectern_input");
        public static final StreamCodec<ByteBuf, LecternInput> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC,
                LecternInput::pos, ByteBufCodecs.VAR_INT, LecternInput::buttons, LecternInput::new);
        @Override public Type<LecternInput> type() { return TYPE; }
    }

    public record LecternMode(BlockPos pos, boolean active) implements CustomPacketPayload {
        public static final Type<LecternMode> TYPE = PrivateRedstonePackets.type("private_lectern_mode");
        public static final StreamCodec<ByteBuf, LecternMode> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC,
                LecternMode::pos, ByteBufCodecs.BOOL, LecternMode::active, LecternMode::new);
        @Override public Type<LecternMode> type() { return TYPE; }
    }

    public record TypewriterInput(BlockPos pos, int key, boolean down) implements CustomPacketPayload {
        public static final Type<TypewriterInput> TYPE = PrivateRedstonePackets.type("private_typewriter_input");
        public static final StreamCodec<ByteBuf, TypewriterInput> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC,
                TypewriterInput::pos, ByteBufCodecs.VAR_INT, TypewriterInput::key, ByteBufCodecs.BOOL, TypewriterInput::down,
                TypewriterInput::new);
        @Override public Type<TypewriterInput> type() { return TYPE; }
    }

    public record TypewriterMode(BlockPos pos, boolean active) implements CustomPacketPayload {
        public static final Type<TypewriterMode> TYPE = PrivateRedstonePackets.type("private_typewriter_mode");
        public static final StreamCodec<ByteBuf, TypewriterMode> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC,
                TypewriterMode::pos, ByteBufCodecs.BOOL, TypewriterMode::active, TypewriterMode::new);
        @Override public Type<TypewriterMode> type() { return TYPE; }
    }

    public record MenuEdit(int container, int action, int first, int second) implements CustomPacketPayload {
        public static final Type<MenuEdit> TYPE = PrivateRedstonePackets.type("private_redstone_edit");
        public static final StreamCodec<ByteBuf, MenuEdit> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT,
                MenuEdit::container, ByteBufCodecs.VAR_INT, MenuEdit::action, ByteBufCodecs.VAR_INT, MenuEdit::first,
                ByteBufCodecs.VAR_INT, MenuEdit::second, MenuEdit::new);
        @Override public Type<MenuEdit> type() { return TYPE; }
    }

    public record CopyController(BlockPos pos, boolean offHand, List<Integer> keys) implements CustomPacketPayload {
        public static final Type<CopyController> TYPE = PrivateRedstonePackets.type("private_typewriter_copy");
        public static final StreamCodec<ByteBuf, CopyController> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC,
                CopyController::pos, ByteBufCodecs.BOOL, CopyController::offHand,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(PrivateControllerItem.BUTTONS)), CopyController::keys, CopyController::new);
        @Override public Type<CopyController> type() { return TYPE; }
    }

    public record TypewriterKeys(int container, List<KeyboardEntry> entries) implements CustomPacketPayload {
        public static final Type<TypewriterKeys> TYPE = PrivateRedstonePackets.type("private_typewriter_keys");
        public static final StreamCodec<RegistryFriendlyByteBuf, TypewriterKeys> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TypewriterKeys::container, PrivateRedstone.TYPEWRITER_KEYS_CODEC,
                TypewriterKeys::entries, TypewriterKeys::new);
        @Override public Type<TypewriterKeys> type() { return TYPE; }
    }
}
