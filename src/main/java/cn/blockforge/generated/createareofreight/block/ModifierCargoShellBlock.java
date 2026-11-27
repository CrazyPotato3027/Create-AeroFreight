// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** 紫色词条货柜外壳；物理档位写入方块状态，Sable 可在烘焙碰撞体时读取。 */
public final class ModifierCargoShellBlock extends CargoShellBlock implements BlockWithSubLevelCollisionCallback {
    public static final EnumProperty<Friction> FRICTION = EnumProperty.create("friction", Friction.class);
    public static final EnumProperty<Mass> MASS = EnumProperty.create("mass", Mass.class);
    public static final EnumProperty<Elasticity> ELASTICITY = EnumProperty.create("elasticity", Elasticity.class);
    public static final EnumProperty<Strength> STRENGTH = EnumProperty.create("strength", Strength.class);

    public ModifierCargoShellBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(FRICTION, Friction.STANDARD)
                .setValue(MASS, Mass.STANDARD)
                .setValue(ELASTICITY, Elasticity.STANDARD)
                .setValue(STRENGTH, Strength.STANDARD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FRICTION, MASS, ELASTICITY, STRENGTH);
    }

    @Override
    public BlockSubLevelCollisionCallback sable$getCallback() {
        return ModifierCargoCollision.CALLBACK;
    }

    public static BlockState applyProfiles(BlockState state, String friction, String mass,
                                           String elasticity, String strength) {
        if (!(state.getBlock() instanceof ModifierCargoShellBlock)) return state;
        return state.setValue(FRICTION, Friction.byName(friction))
                .setValue(MASS, Mass.byName(mass))
                .setValue(ELASTICITY, Elasticity.byName(elasticity))
                .setValue(STRENGTH, Strength.byName(strength));
    }

    public enum Friction implements StringRepresentable {
        SLIPPERY("slippery"), STANDARD("standard"), GRIPPY("grippy"), STICKY("sticky");
        private final String name;
        Friction(String name) { this.name = name; }
        @Override public String getSerializedName() { return name; }
        static Friction byName(String name) {
            for (Friction value : values()) if (value.name.equals(name)) return value;
            return STANDARD;
        }
    }

    public enum Mass implements StringRepresentable {
        EXTREME_LIGHT("extreme_light"), ULTRALIGHT("ultralight"), LIGHT("light"),
        STANDARD("standard"), HEAVY("heavy"), ULTRAHEAVY("ultraheavy");
        private final String name;
        Mass(String name) { this.name = name; }
        @Override public String getSerializedName() { return name; }
        static Mass byName(String name) {
            for (Mass value : values()) if (value.name.equals(name)) return value;
            return STANDARD;
        }
    }

    public enum Elasticity implements StringRepresentable {
        STANDARD("standard"), BOUNCY("bouncy");
        private final String name;
        Elasticity(String name) { this.name = name; }
        @Override public String getSerializedName() { return name; }
        static Elasticity byName(String name) {
            for (Elasticity value : values()) if (value.name.equals(name)) return value;
            return STANDARD;
        }
    }

    public enum Strength implements StringRepresentable {
        FRAGILE("fragile", 6.0D), STANDARD("standard", Double.POSITIVE_INFINITY);
        private final String name;
        private final double triggerVelocity;
        Strength(String name, double triggerVelocity) {
            this.name = name;
            this.triggerVelocity = triggerVelocity;
        }
        @Override public String getSerializedName() { return name; }
        public double triggerVelocity() { return triggerVelocity; }
        static Strength byName(String name) {
            for (Strength value : values()) if (value.name.equals(name)) return value;
            return STANDARD;
        }
    }
}
