// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.mixin.entity.LivingSoundVolumeInvoker;
import cn.blockforge.generated.createareofreight.mixin.entity.MobAmbientSoundInvoker;
import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.Sable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;

/** Tracks occupied cages only and emits their ambient sounds on the server thread. */
final class FreightCageSounds {
    private static final int CHECK_INTERVAL = 20;
    private static final int MIN_DELAY = 160;
    private static final int MAX_EXTRA_DELAY = 160;
    private static final double READY_RADIUS = 16;
    private static final Map<ServerLevel, Map<FreightCageBlockEntity, Playback>> ACTIVE = new IdentityHashMap<>();

    private FreightCageSounds() {}

    static void register(IEventBus gameBus) {
        gameBus.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel server && server.getGameTime() % CHECK_INTERVAL == 0) {
                tick(server);
            }
        });
        gameBus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel server) ACTIVE.remove(server);
        });
    }

    static void track(FreightCageBlockEntity cage) {
        if (cage.getLevel() instanceof ServerLevel server && cage.occupied() && !cage.isRemoved()) {
            ACTIVE.computeIfAbsent(server, ignored -> new IdentityHashMap<>())
                    .computeIfAbsent(cage, ignored -> new Playback(nextTime(server)));
        }
    }

    static void stop(FreightCageBlockEntity cage) {
        if (!(cage.getLevel() instanceof ServerLevel server)) return;
        var cages = ACTIVE.get(server);
        if (cages != null) {
            cages.remove(cage);
            if (cages.isEmpty()) ACTIVE.remove(server);
        }
    }

    private static long nextTime(ServerLevel server) {
        return server.getGameTime() + MIN_DELAY + server.getRandom().nextInt(MAX_EXTRA_DELAY + 1);
    }

    private static void tick(ServerLevel server) {
        var cages = ACTIVE.get(server);
        if (cages == null) return;
        long now = server.getGameTime();
        var due = new ArrayList<FreightCageBlockEntity>();
        var entries = cages.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            var cage = entry.getKey();
            if (cage.isRemoved() || !cage.occupied()) {
                entries.remove();
            } else if (entry.getValue().next <= now) {
                if (FreightCageLayout.cageAt(server, cage.getBlockPos()) != cage) {
                    entries.remove();
                } else {
                    entry.getValue().next = nextTime(server);
                    due.add(cage);
                }
            }
        }
        if (cages.isEmpty()) ACTIVE.remove(server);

        // Sound events can call back into other mods. Don't post them while iterating the registry.
        for (var cage : due) {
            var playback = cages.get(cage);
            if (playback == null || !cage.occupied() || cage.isRemoved()) continue;
            var center = cage.layout().bounds().getCenter();
            var body = Sable.HELPER.getContaining(cage);
            var point = body == null ? center : body.logicalPose().transformPosition(center);
            if (!server.hasNearbyAlivePlayer(point.x, point.y, point.z, READY_RADIUS)) continue;
            if (playback.cue == null) {
                playback.cue = resolveCue(server, cage, point);
            }
            var cue = playback.cue;
            if (cue == null) {
                stop(cage);
            } else {
                server.playSound(null, point.x, point.y, point.z, cue.sound(), cue.source(), cue.volume(), cue.pitch());
            }
        }
    }

    @Nullable
    private static Cue resolveCue(ServerLevel server, FreightCageBlockEntity cage, Vec3 point) {
        try {
            // Create a detached instance only when a listener is nearby. It is neither spawned nor ticked.
            var entity = EntityType.create(cage.captive().copy(), server).orElse(null);
            if (!(entity instanceof Mob mob) || mob.isSilent()) return null;
            mob.setPos(point.x, point.y, point.z);
            var sound = ((MobAmbientSoundInvoker) mob).aerofreight$getAmbientSound();
            float volume = ((LivingSoundVolumeInvoker) mob).aerofreight$getSoundVolume();
            float pitch = mob.getVoicePitch();
            if (sound == null || !Float.isFinite(volume) || volume <= 0 || !Float.isFinite(pitch) || pitch <= 0) return null;
            return new Cue(sound, mob.getSoundSource(), volume, pitch);
        } catch (RuntimeException ex) {
            LogUtils.getLogger().warn("Could not get the ambient sound for a freight cage at {}", cage.getBlockPos(), ex);
            return null;
        }
    }

    private record Cue(SoundEvent sound, SoundSource source, float volume, float pitch) {}

    private static final class Playback {
        private long next;
        private Cue cue;

        Playback(long next) {
            this.next = next;
        }
    }
}
