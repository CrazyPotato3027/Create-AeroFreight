// SPDX-License-Identifier: MPL-2.0

import cn.blockforge.generated.createareofreight.PlayerStationData;
import cn.blockforge.generated.createareofreight.PlayerStationAnnouncementPayload;
import cn.blockforge.generated.createareofreight.StationLikeCooldownData;
import cn.blockforge.generated.createareofreight.StationLikePayload;
import cn.blockforge.generated.createareofreight.StationStatistics;
import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.block.PlayerDispatchStationMenu;
import cn.blockforge.generated.createareofreight.infrastructure.network.StationDeliveryOrder;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;

import java.util.UUID;

/** Runs actual station persistence, bounded history, counters, cooldowns and wire codecs. */
public final class StationReputationRegression {
    private static final UUID OWNER = UUID.fromString("17ff1460-af5b-45f8-b1a0-dc10b0000001");
    private static final UUID VISITOR = UUID.fromString("17ff1460-af5b-45f8-b1a0-dc10b0000002");
    private static final BlockPos POSITION = new BlockPos(13, 64, -19);

    public static void main(String[] args) throws ReflectiveOperationException {
        testCountersAndMigration();
        testCooldown();
        testSnapshotsAndPackets();
        testDeliverySnapshot();
        System.out.println("Station reputation passed: migration, cumulative delivery, repeated likes, station identity, cooldown persistence and wire codecs.");
    }

    private static void testDeliverySnapshot() throws ReflectiveOperationException {
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(),
                java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var constructor = StationWorldData.FreightOrder.class.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        var order = (StationWorldData.FreightOrder) constructor.newInstance("DELIVERY-1", "mechanical", false,
                100, 1, 1, 1, 1, 1, 0L, 1L, POSITION, -1, "", 100, 0L, false, "", "general",
                cn.blockforge.generated.createareofreight.OrderIntroduction.EMPTY, "",
                cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource.NORMAL);
        var first = ActiveFreightOrder.accept(order, POSITION.north(), POSITION.north(), OWNER.toString(), 20);
        var replacement = ActiveFreightOrder.accept(order, POSITION.north(), POSITION.north(), VISITOR.toString(), 20);
        var expected = StationDeliveryOrder.of(OWNER, first);
        require(expected.matches(first) && !expected.matches(replacement),
                "Reusing the same display ID and tick must not match another cargo");

        var write = PlayerDispatchStationMenu.class.getDeclaredMethod("writeDeliveryOrders", RegistryFriendlyByteBuf.class, java.util.List.class);
        var read = PlayerDispatchStationMenu.class.getDeclaredMethod("readDeliveryOrders", RegistryFriendlyByteBuf.class);
        write.setAccessible(true);
        read.setAccessible(true);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            write.invoke(null, buffer, java.util.Collections.nCopies(513, expected));
            buffer.writeInt(0x12345678);
            var decoded = (java.util.List<?>) read.invoke(null, buffer);
            require(decoded.size() == 512 && decoded.stream().allMatch(expected::equals) && buffer.readInt() == 0x12345678,
                    "Over-limit delivery lists must leave following menu data aligned");
        } finally {
            buffer.release();
        }
    }

    private static void testCountersAndMigration() {
        CompoundTag legacy = station();
        ListTag history = new ListTag();
        for (int i = 0; i < 128; i++) {
            CompoundTag delivery = new CompoundTag();
            delivery.putUUID("Submitter", VISITOR);
            delivery.putString("Name", "Visitor");
            delivery.putLong("RealTimeMillis", 1L + i);
            history.add(delivery);
        }
        legacy.put("Submissions", history);
        PlayerStationData data = load(legacy);
        require(data.deliveredCargoCount(POSITION) == 128, "legacy stations recover retained history only");
        require(data.isDirty(), "migrated station identity must be saved even without later gameplay");
        for (int i = 0; i < 200; i++) data.addSubmission(null, POSITION, VISITOR, "Visitor");
        require(data.deliveredCargoCount(POSITION) == 328 && data.submissionsAt(POSITION).size() == 128,
                "history pruning must never reduce the all-time delivery count");
        require(data.setAnnouncement(POSITION, "Welcome", true, true), "announcement settings must be stored together");
        CompoundTag saved = savedStation(data);
        UUID stationId = saved.getUUID("StationId");
        require(!data.addLike(POSITION, stationId, OWNER), "self likes must be rejected on the server");
        require(!data.addLike(POSITION, UUID.randomUUID(), VISITOR), "a stale station instance must be rejected");
        require(data.addLike(POSITION, stationId, VISITOR) && data.addLike(POSITION, stationId, VISITOR)
                && data.likeCount(POSITION) == 2, "the same visitor may like again after the service cooldown");
        data = load(savedStation(data));
        require(data.deliveredCargoCount(POSITION) == 328 && data.likeCount(POSITION) == 2
                        && data.showAnnouncementLikes(POSITION) && data.showAnnouncementDeliveries(POSITION)
                        && data.announcementAt(POSITION).equals("Welcome")
                        && savedStation(data).getUUID("StationId").equals(stationId),
                "counters, visibility, announcement and station identity must survive reloads");

        PlayerStationData replacement = load(station());
        require(!replacement.addLike(POSITION, stationId, VISITOR), "replacement stations must not accept old GUI requests");
        require(replacement.likeCount(POSITION) == 0 && replacement.deliveredCargoCount(POSITION) == 0,
                "new stations start with zero counters");
        saved.putLong("DeliveredCargoCount", Long.MAX_VALUE);
        saved.putLong("LikeCount", Long.MAX_VALUE);
        data = load(saved);
        data.addSubmission(null, POSITION, VISITOR, "Visitor");
        require(data.deliveredCargoCount(POSITION) == Long.MAX_VALUE && !data.addLike(POSITION, stationId, VISITOR),
                "counters must not overflow to a negative value");
        saved.putLong("DeliveredCargoCount", -1);
        saved.putLong("LikeCount", -1);
        data = load(saved);
        require(data.deliveredCargoCount(POSITION) == 0 && data.likeCount(POSITION) == 0, "invalid negative counters are clamped");
        saved.putBoolean("Submit", false);
        data = load(saved);
        data.addSubmission(null, POSITION, VISITOR, "Visitor");
        require(data.deliveredCargoCount(POSITION) == 0, "disabled submission paths must not record a delivery");
    }

    private static void testCooldown() {
        long now = System.currentTimeMillis();
        StationLikeCooldownData cooldown = new StationLikeCooldownData();
        require(cooldown.remainingMillis(VISITOR, now) == 0, "new players may like immediately");
        cooldown.recordLike(VISITOR, now);
        require(cooldown.remainingMillis(VISITOR, now) == 3_600_000L
                        && cooldown.remainingMillis(OWNER, now) == 0,
                "the cooldown belongs to the player, not a station, world dimension or owner");
        StationLikeCooldownData restored = StationLikeCooldownData.load(cooldown.save(new CompoundTag(), null), null);
        require(restored.remainingMillis(VISITOR, now + 1000L) == 3_599_000L,
                "restarting must not discard the remaining cooldown");
        require(restored.remainingMillis(VISITOR, now + 3_599_999L) == 1
                        && restored.remainingMillis(VISITOR, now + 3_600_000L) == 0,
                "the cooldown expires at one real hour, including offline time");
        require(restored.save(new CompoundTag(), null).getList("Cooldowns", 10).isEmpty(),
                "expired cooldown UUIDs must be removed instead of accumulating forever");
        cooldown.recordLike(VISITOR, now);
        require(cooldown.remainingMillis(VISITOR, now - 3_600_000L) == 3_600_000L
                        && cooldown.remainingMillis(VISITOR, now - 3_599_000L) == 3_599_000L,
                "backwards clock changes must adjust the deadline once and continue counting down");
    }

    private static void testSnapshotsAndPackets() {
        StationStatistics stats = new StationStatistics(POSITION, UUID.randomUUID(), OWNER, "Owner",
                1000L, 19L, true, true, "");
        require(stats.hasAnnouncement() && StationStatistics.load(stats.save()).equals(stats),
                "statistics-only announcements and complete counter snapshots must be supported");
        var bytes = Unpooled.buffer();
        try {
            PlayerStationAnnouncementPayload announcement = new PlayerStationAnnouncementPayload(13, 64, -19, "Hello", true, false);
            PlayerStationAnnouncementPayload.STREAM_CODEC.encode(bytes, announcement);
            require(PlayerStationAnnouncementPayload.STREAM_CODEC.decode(bytes).equals(announcement),
                    "announcement visibility flags must round trip without shifting the packet");
            bytes.clear();
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(bytes, RegistryAccess.EMPTY);
            StationLikePayload like = new StationLikePayload(4, POSITION, stats.stationId());
            StationLikePayload.STREAM_CODEC.encode(buffer, like);
            require(StationLikePayload.STREAM_CODEC.decode(buffer).equals(like), "likes must carry the exact menu and station instance");
        } finally {
            bytes.release();
        }
    }

    private static CompoundTag station() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("X", POSITION.getX()); tag.putInt("Y", POSITION.getY()); tag.putInt("Z", POSITION.getZ());
        tag.putUUID("Owner", OWNER);
        tag.putBoolean("Submit", true);
        return tag;
    }

    private static PlayerStationData load(CompoundTag station) {
        CompoundTag tag = new CompoundTag();
        ListTag stations = new ListTag();
        stations.add(station);
        tag.put("Stations", stations);
        return PlayerStationData.load(tag, null);
    }

    private static CompoundTag savedStation(PlayerStationData data) {
        return data.save(new CompoundTag(), null).getList("Stations", 10).getCompound(0);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
