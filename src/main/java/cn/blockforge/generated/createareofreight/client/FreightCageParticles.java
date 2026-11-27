// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;

public final class FreightCageParticles implements IClientBlockExtensions {
    private static final int BREAK_PARTICLES = 8;

    @Override
    public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine particles) {
        if (!(level instanceof ClientLevel client)) return true;
        var random = client.getRandom();
        var ironBars = Blocks.IRON_BARS.defaultBlockState();
        for (int i = 0; i < BREAK_PARTICLES; i++) {
            double x = (random.nextDouble() - 0.5) * 0.7;
            double y = (random.nextDouble() - 0.5) * 0.7;
            double z = (random.nextDouble() - 0.5) * 0.7;
            var fragment = new TerrainParticle(client, pos.getX() + 0.5 + x, pos.getY() + 0.5 + y,
                    pos.getZ() + 0.5 + z, x, y, z, ironBars, pos);
            particles.add(fragment.scale(0.75f));
        }
        return true;
    }
}
