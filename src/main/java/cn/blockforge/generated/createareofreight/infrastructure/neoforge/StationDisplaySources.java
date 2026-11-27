// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.infrastructure.neoforge;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.block.RouteDispatchStationBlock;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementConfig;
import cn.blockforge.generated.createareofreight.PlayerStationData;
import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/** Integrates via Create's public registry and block-source API, without a core block entity. */
public final class StationDisplaySources {
    private static final DeferredRegister<DisplaySource> SOURCES =
            DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, GeneratedMod.MOD_ID);
    private static final Supplier<DisplaySource> DELIVERIES = SOURCES.register("station_deliveries", () -> new CounterSource(false));
    private static final Supplier<DisplaySource> LIKES = SOURCES.register("station_likes", () -> new CounterSource(true));
    private static final Supplier<DisplaySource> ANNOUNCEMENT = SOURCES.register("station_announcement", AnnouncementSource::new);
    private static final Supplier<DisplaySource> TYPEWRITER_TEXT = SOURCES.register("private_typewriter_text", TypewriterSource::new);

    private StationDisplaySources() {}

    public static void register(IEventBus modBus) {
        cn.blockforge.generated.createareofreight.compat.migration.NamespaceMigration.aliases(SOURCES);
        SOURCES.register(modBus);
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            DisplaySource.BY_BLOCK.add(GeneratedMod.PLAYER_DISPATCH_STATION.get(), DELIVERIES.get());
            DisplaySource.BY_BLOCK.add(GeneratedMod.PLAYER_DISPATCH_STATION.get(), LIKES.get());
            DisplaySource.BY_BLOCK.add(GeneratedMod.PLAYER_DISPATCH_STATION.get(), ANNOUNCEMENT.get());
            DisplaySource.BY_BLOCK.add(GeneratedMod.PLAYER_DEDICATED_LINE_STATION.get(), DELIVERIES.get());
            DisplaySource.BY_BLOCK.add(GeneratedMod.PLAYER_DEDICATED_LINE_STATION.get(), LIKES.get());
            DisplaySource.BY_BLOCK.add(GeneratedMod.PLAYER_DEDICATED_LINE_STATION.get(), ANNOUNCEMENT.get());
            DisplaySource.BY_BLOCK.add(cn.blockforge.generated.createareofreight.registry.PrivateRedstone.TYPEWRITER.get(), TYPEWRITER_TEXT.get());
        }));
    }

    private static final class TypewriterSource extends MultilineDisplaySource {
        @Override protected String readText(DisplayLinkContext context) {
            return context.getSourceBlockEntity() instanceof cn.blockforge.generated.createareofreight.block.PrivateRedstoneEntity typewriter
                    ? typewriter.typedText() : "";
        }

        @Override public Component getName() {
            return Component.translatable("display_source.create_aerofreight.private_typewriter_text");
        }
    }

    interface TrackedSource {
        int changeMask();
        String textAt(PlayerStationData data, BlockPos pos, PlayerStationData.DisplayCounters counters);
    }

    static final class CounterSource extends DisplaySource implements TrackedSource {
        private final boolean likes;

        private CounterSource(boolean likes) { this.likes = likes; }

        @Override
        public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
            if (!(context.level() instanceof ServerLevel level) || !level.hasChunkAt(context.getSourcePos())
                    || !RouteDispatchStationBlock.isPlayerOwnedStation(level.getBlockState(context.getSourcePos()))) return EMPTY;
            PlayerStationData data = PlayerStationData.get(level);
            var counters = data.displayCountersAt(context.getSourcePos());
            StationDisplayRefresh.observed(level, context.blockEntity());
            if (counters == null) return EMPTY;
            return List.of(Component.literal(textAt(data, context.getSourcePos(), counters)));
        }

        @Override public int changeMask() { return likes ? PlayerStationData.DISPLAY_LIKES : PlayerStationData.DISPLAY_DELIVERIES; }

        @Override
        public String textAt(PlayerStationData data, BlockPos pos, PlayerStationData.DisplayCounters counters) {
            return counters == null ? "" : Long.toString(likes ? counters.likes() : counters.deliveries());
        }

        // Create otherwise transfers and pulses even if the text has not changed.
        @Override public boolean shouldPassiveReset() { return false; }

        @Override public Component getName() {
            return Component.translatable(likes ? "display_source.create_aerofreight.station_likes"
                    : "display_source.create_aerofreight.station_deliveries");
        }
    }

    private static final class AnnouncementSource extends MultilineDisplaySource implements TrackedSource {
        @Override
        public void transferData(DisplayLinkContext context, DisplayTarget target, int start) {
            if (context.level() instanceof ServerLevel level) StationDisplayRefresh.observed(level, context.blockEntity());
            super.transferData(context, target, start);
        }

        @Override
        protected String readText(DisplayLinkContext context) {
            if (!(context.level() instanceof ServerLevel level) || !level.hasChunkAt(context.getSourcePos())
                    || !RouteDispatchStationBlock.isPlayerOwnedStation(level.getBlockState(context.getSourcePos()))) return "";
            return announcementAt(PlayerStationData.get(level), context.getSourcePos());
        }

        private static String announcementAt(PlayerStationData data, BlockPos pos) {
            return PlayerStationAnnouncementConfig.publishableText(data.announcementAt(pos));
        }

        @Override public int changeMask() { return PlayerStationData.DISPLAY_ANNOUNCEMENT; }

        @Override
        public String textAt(PlayerStationData data, BlockPos pos, PlayerStationData.DisplayCounters counters) {
            return announcementAt(data, pos);
        }

        @Override public boolean shouldPassiveReset() { return false; }

        @Override
        public Component getName() {
            return Component.translatable("display_source.create_aerofreight.station_announcement");
        }
    }
}
