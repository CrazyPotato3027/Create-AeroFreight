// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.ModifierOrderConfig;
import cn.blockforge.generated.createareofreight.api.event.CargoDamageCause;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightLifecycleEvents;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 词条外壳的单点碰撞破坏队列。回调保留当前接触，货物会先接受碰撞冲量；
 * 方块在服务器 tick 末尾删除，避免默认易碎回调清空接触点后连续穿透多层外壳。
 */
public final class ModifierCargoCollision {
    private static final ConcurrentLinkedQueue<PendingBreak> QUEUE = new ConcurrentLinkedQueue<>();
    private static final Set<BreakKey> QUEUED = ConcurrentHashMap.newKeySet();

    public static final BlockSubLevelCollisionCallback CALLBACK = (hitBlockPos, otherHitBlockPos,
                                                                    impactPosition, impactVelocity) -> {
        SubLevelPhysicsSystem system = SubLevelPhysicsSystem.getCurrentlySteppingSystem();
        if (system == null) return BlockSubLevelCollisionCallback.CollisionResult.NONE;
        ServerLevel level = system.getLevel();
        BlockState state = level.getBlockState(hitBlockPos);
        if (!(state.getBlock() instanceof ModifierCargoShellBlock)
                || !state.hasProperty(ModifierCargoShellBlock.STRENGTH)) {
            return BlockSubLevelCollisionCallback.CollisionResult.NONE;
        }
        ModifierCargoShellBlock.Strength strength = state.getValue(ModifierCargoShellBlock.STRENGTH);
        if (strength != ModifierCargoShellBlock.Strength.FRAGILE) {
            return BlockSubLevelCollisionCallback.CollisionResult.NONE;
        }
        double threshold = strength.triggerVelocity();
        if (impactVelocity * impactVelocity < threshold * threshold) {
            return BlockSubLevelCollisionCallback.CollisionResult.NONE;
        }
        BreakKey key = new BreakKey(level, hitBlockPos.immutable());
        if (QUEUED.add(key)) QUEUE.add(new PendingBreak(key));
        return new BlockSubLevelCollisionCallback.CollisionResult(JOMLConversion.ZERO, false);
    };

    private ModifierCargoCollision() {}

    public static void drain(ServerLevel level) {
        int processed = 0;
        int inspected = QUEUE.size();
        while (processed < ModifierOrderConfig.maxCollisionBreaksPerTick() && inspected-- > 0) {
            PendingBreak pending = QUEUE.poll();
            if (pending == null) break;
            if (pending.key.level != level) {
                QUEUE.add(pending);
                continue;
            }
            QUEUED.remove(pending.key);
            BlockState state = level.getBlockState(pending.key.position);
            if (state.getBlock() instanceof ModifierCargoShellBlock) {
                var containing = Sable.HELPER.getContaining(level, pending.key.position);
                if (level.destroyBlock(pending.key.position, false) && containing instanceof ServerSubLevel cargo) {
                    FreightLifecycleEvents.postCargoDamaged(cargo, pending.key.position, state,
                            null, CargoDamageCause.COLLISION);
                }
            }
            processed++;
        }
    }

    private record PendingBreak(BreakKey key) {}

    /** ServerLevel 使用对象身份区分维度实例；BlockPos 已固定为不可变值。 */
    private record BreakKey(ServerLevel level, BlockPos position) {}
}
