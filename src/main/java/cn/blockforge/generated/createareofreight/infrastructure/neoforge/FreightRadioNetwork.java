// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementConfig;
import cn.blockforge.generated.createareofreight.block.FreightRadioBlockEntity;
import cn.blockforge.generated.createareofreight.block.FreightRadioMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static cn.blockforge.generated.createareofreight.LocalizedMessages.text;

public final class FreightRadioNetwork {
    public static final int MAX_TEXT_UNITS = PlayerStationAnnouncementConfig.RADIO_MAX_LENGTH * 2;
    // At most one transmitter per chunk in the diameter of a 64-chunk radius.
    private static final int MAX_CANDIDATES = 129 * 129;
    private static Consumer<Snapshot> snapshotHandler = ignored -> {};
    private static Consumer<EditResult> editHandler = ignored -> {};

    private FreightRadioNetwork() {}

    public static void register(IEventBus bus) {
        bus.addListener(FreightRadioNetwork::registerPayloads);
    }

    public static void setClientHandlers(Consumer<Snapshot> snapshot, Consumer<EditResult> edit) {
        snapshotHandler = snapshot;
        editHandler = edit;
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("freight-radio-1")
                .playToClient(Snapshot.TYPE, Snapshot.CODEC, (packet, context) ->
                        context.enqueueWork(() -> snapshotHandler.accept(packet)))
                .playToServer(Selection.TYPE, Selection.CODEC, (packet, context) ->
                        context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) FreightRadioRuntime.reply(player, packet);
                        }))
                .playToServer(Edit.TYPE, Edit.CODEC, (packet, context) ->
                        context.enqueueWork(() -> {
                            if (context.player() instanceof ServerPlayer player) edit(player, packet);
                        }))
                .playToClient(EditResult.TYPE, EditResult.CODEC, (packet, context) ->
                        context.enqueueWork(() -> editHandler.accept(packet)));
    }

    private static void edit(ServerPlayer player, Edit edit) {
        if (!(player.containerMenu instanceof FreightRadioMenu menu) || menu.containerId != edit.containerId()) return;
        FreightRadioBlockEntity radio = menu.radio();
        if (radio == null || !menu.stillValid(player)) return;
        String error = "";
        if (radio.isTransmitter()) {
            var validation = PlayerStationAnnouncementConfig.validateRadio(edit.message());
            if (validation.success()) radio.updateMessage(validation.normalizedText());
            else error = validation.message();
        } else if (edit.range() >= 1 && edit.range() <= FreightRadioBlockEntity.MAX_RANGE) {
            radio.updateRange(edit.range());
        } else {
            error = text("message.create_aerofreight.radio.invalid_range", "接收范围必须在 1 到 64 区块之间");
        }
        PacketDistributor.sendToPlayer(player, new EditResult(menu.containerId, error));
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, path));
    }

    public record Snapshot(BlockPos receiver, long request, List<BlockPos> candidates) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = FreightRadioNetwork.type("radio_snapshot");
        public static final StreamCodec<ByteBuf, Snapshot> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Snapshot::receiver,
                ByteBufCodecs.VAR_LONG, Snapshot::request,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_CANDIDATES)), Snapshot::candidates,
                Snapshot::new);
        @Override public Type<Snapshot> type() { return TYPE; }
    }

    public record Selection(BlockPos receiver, long request, Optional<BlockPos> source) implements CustomPacketPayload {
        public static final Type<Selection> TYPE = FreightRadioNetwork.type("radio_selection");
        public static final StreamCodec<ByteBuf, Selection> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Selection::receiver,
                ByteBufCodecs.VAR_LONG, Selection::request,
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Selection::source,
                Selection::new);
        @Override public Type<Selection> type() { return TYPE; }
    }

    public record Edit(int containerId, String message, int range) implements CustomPacketPayload {
        public static final Type<Edit> TYPE = FreightRadioNetwork.type("radio_edit");
        public static final StreamCodec<ByteBuf, Edit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Edit::containerId,
                ByteBufCodecs.stringUtf8(MAX_TEXT_UNITS), Edit::message,
                ByteBufCodecs.VAR_INT, Edit::range,
                Edit::new);
        @Override public Type<Edit> type() { return TYPE; }
    }

    public record EditResult(int containerId, String error) implements CustomPacketPayload {
        public static final Type<EditResult> TYPE = FreightRadioNetwork.type("radio_edit_result");
        public static final StreamCodec<ByteBuf, EditResult> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, EditResult::containerId,
                ByteBufCodecs.stringUtf8(4096), EditResult::error,
                EditResult::new);
        @Override public Type<EditResult> type() { return TYPE; }
    }
}
