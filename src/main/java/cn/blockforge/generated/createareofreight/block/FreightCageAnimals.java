// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.FreightGameplayConfig;
import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

import java.util.Comparator;
import java.util.List;

final class FreightCageAnimals {
    private static final double LEASH_SEARCH_RANGE = 10;
    private static final List<String> VISUAL_TAGS = List.of("id", "Age", "IsBaby", "Color", "Sheared", "Variant",
            "variant", "Type", "type", "CatType", "RabbitType", "CollarColor", "Saddle", "DecorItem", "SaddleItem",
            "Pattern", "Horns", "HasLeftHorn", "HasRightHorn", "BodyArmorItem", "body_armor_item");

    private FreightCageAnimals() {}

    static CompoundTag appearance(CompoundTag data) {
        var view = new CompoundTag();
        for (String key : VISUAL_TAGS) {
            var value = data.get(key);
            if (value != null && value.sizeInBytes() <= 2048) view.put(key, value.copy());
        }
        return view;
    }

    static boolean capture(ServerLevel level, Player player, FreightCageBlockEntity cage, BlockPos clicked) {
        if (cage.occupied()) return false;
        Vec3 center = toWorld(level, clicked, Vec3.atCenterOf(clicked));
        var nearby = level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(LEASH_SEARCH_RANGE), entity ->
                        entity.isAlive() && entity.getType().canSerialize() && !entity.isPassenger() && !entity.isVehicle()
                                && entity instanceof Leashable leash && leash.getLeashHolder() == player);
        nearby.sort(Comparator.comparingDouble(entity -> worldPosition(level, entity).distanceToSqr(center)));
        boolean oversized = false;
        for (LivingEntity entity : nearby) {
            if (worldPosition(level, entity).distanceToSqr(center) > LEASH_SEARCH_RANGE * LEASH_SEARCH_RANGE) continue;
            if (!fits(entity, cage.layout())) {
                oversized = true;
                continue;
            }
            if (store(cage, entity)) return true;
        }
        if (oversized) FreightCageBlock.tell(player, "too_large");
        return oversized;
    }

    static boolean captureFromRoof(ServerLevel level, FreightCageBlockEntity cage) {
        if (cage.occupied()) return false;
        var box = cage.layout();
        var bounds = box.bounds();
        double roof = bounds.maxY + 1;
        var volume = new AABB(bounds.minX, roof, bounds.minZ, bounds.maxX,
                roof + FreightGameplayConfig.cageCatcherSearchHeight(), bounds.maxZ);
        var body = Sable.HELPER.getContaining(level, cage.getBlockPos());
        var worldVolume = body == null ? volume : new BoundingBox3d(volume).transform(body.logicalPose()).toMojang();
        var center = volume.getCenter();
        var nearby = level.getEntitiesOfClass(LivingEntity.class, worldVolume, entity -> {
            if (entity instanceof Player || entity instanceof ArmorStand || !entity.isAlive()
                    || !entity.getType().canSerialize() || entity.isPassenger() || entity.isVehicle()
                    || entity.getType().is(Tags.EntityTypes.BOSSES)
                    || entity.getHealth() > FreightGameplayConfig.cageCatcherHealthThreshold(entity.getMaxHealth())
                    || !fits(entity, box)) return false;
            // A tilted roof's broad-phase box also covers places outside the actual capture volume.
            return body == null || volume.contains(body.logicalPose().transformPositionInverse(worldPosition(level, entity)));
        });
        Vec3 worldCenter = body == null ? center : body.logicalPose().transformPosition(center);
        nearby.sort(Comparator.comparingDouble(entity -> worldPosition(level, entity).distanceToSqr(worldCenter)));
        for (LivingEntity entity : nearby) if (store(cage, entity)) return true;
        return false;
    }

    private static boolean store(FreightCageBlockEntity cage, LivingEntity entity) {
        if (cage.occupied()) return false;
        var data = new CompoundTag();
        if (!entity.save(data)) return false;
        for (String key : List.of(Leashable.LEASH_TAG, "leash", "Leash", "Pos", "Motion", "Rotation", "FallDistance",
                "Passengers", "RootVehicle", "PortalCooldown")) data.remove(key);
        cage.setCaptive(data);
        if (entity instanceof Leashable leash && leash.isLeashed()) leash.dropLeash(true, true);
        entity.discard();
        return true;
    }

    private static Vec3 worldPosition(ServerLevel level, Entity entity) {
        return toWorld(level, entity.blockPosition(), entity.position());
    }

    private static Vec3 toWorld(ServerLevel level, BlockPos reference, Vec3 local) {
        var body = Sable.HELPER.getContaining(level, reference);
        return body == null ? local : body.logicalPose().transformPosition(local);
    }

    static boolean fits(Entity entity, FreightCageLayout box) {
        AABB bounds = FreightCageLayout.entityBounds(entity);
        double epsilon = 0.00001;
        return bounds.getXsize() <= box.width() + epsilon && bounds.getZsize() <= box.width() + epsilon
                && bounds.getYsize() <= box.height() + epsilon;
    }

    static boolean release(ServerLevel level, FreightCageBlockEntity cage) {
        Entity entity;
        try {
            entity = EntityType.create(cage.captive().copy(), level).orElse(null);
        } catch (RuntimeException ex) {
            LogUtils.getLogger().warn("Could not restore the freight cage animal at {}", cage.getBlockPos(), ex);
            return false;
        }
        if (!(entity instanceof LivingEntity) || level.getEntity(entity.getUUID()) != null) return false;

        var box = cage.layout();
        BlockPos door = box.door();
        Vec3 local = Vec3.atBottomCenterOf(door).add(0, 0.125, 0);
        Vec3 direction = Vec3.atLowerCornerOf(box.front().getNormal());
        Vec3 origin = toWorld(level, door, local);
        Vec3 forward = toWorld(level, door, local.add(direction)).subtract(origin).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-forward.x(), forward.z()));
        double start = 0.65 + Math.max(entity.getBbWidth(), 0.25) * 0.5;
        for (int step = 0; step < 4; step++) {
            for (int rise = 0; rise <= 1; rise++) {
                Vec3 pos = origin.add(forward.scale(start + step * 0.5)).add(0, rise, 0);
                entity.moveTo(pos.x, pos.y, pos.z, yaw, 0);
                AABB space = entity.getBoundingBox();
                if (level.isOutsideBuildHeight(entity.blockPosition()) || !level.getWorldBorder().isWithinBounds(space)
                        || !level.hasChunksAt(BlockPos.containing(space.minX, space.minY, space.minZ),
                        BlockPos.containing(space.maxX, space.maxY, space.maxZ))
                        || !level.noCollision(entity, space)
                        || !level.getEntities(entity, space, other -> other instanceof LivingEntity && other.isAlive()).isEmpty()) continue;
                entity.setDeltaMovement(Vec3.ZERO);
                entity.fallDistance = 0;
                if (!level.addFreshEntity(entity)) return false;
                cage.setCaptive(new CompoundTag());
                return true;
            }
        }
        return false;
    }
}
