// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.api.cargo.CargoSpecification;
import cn.blockforge.generated.createareofreight.bootstrap.CargoServices;
import cn.blockforge.generated.createareofreight.api.event.CargoGenerationReason;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

/** 在玩家面前生成可移动货柜，供创造模式检查运输结构。 */
public final class CargoGenerator {
    public static final int CARGO_TYPE_COUNT = 10;
    private static final String[] CARGO_TYPES = {
            "农产", "畜产", "矿物", "建材", "下界", "末地", "机械", "熟食", "酒水", "稀有"
    };

    private CargoGenerator() {
    }

    public static boolean spawn(ServerPlayer player, int type, int size) {
        if (!player.isCreative() || !(player.level() instanceof ServerLevel level)) return false;
        int[] dimensions = dimensions(type, size);
        if (dimensions == null) return false;
        Direction facing = player.getDirection();
        BlockPos origin = BlockPos.containing(player.getEyePosition().add(facing.getStepX() * 3.0,
                -1.0, facing.getStepZ() * 3.0));
        Block core = GeneratedMod.cargoCore(dimensions[0], dimensions[1], dimensions[2]);
        if (!CargoAssembly.canPlace(level, origin, dimensions[0], dimensions[1], dimensions[2], core)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_space_blocked"), false);
            return false;
        }
        Block shell = GeneratedMod.cargoShell(dimensions[0], dimensions[1], dimensions[2]);
        var cargo = CargoAssembly.place(level, origin, player, dimensions[0], dimensions[1], dimensions[2],
                core.defaultBlockState(), GeneratedMod.CARGO_FRAME.get().defaultBlockState(), shell.defaultBlockState());
        if (cargo == null) return false;
        CargoAssembly.tagCargoType(cargo, cargoType(type));
        FreightLifecycleEvents.postCargoGenerated(level, cargo, player,
                dimensions[0], dimensions[1], dimensions[2], CargoGenerationReason.CREATIVE_GENERATOR);
        player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_generated",
                cn.blockforge.generated.createareofreight.BuiltinFreightNames.cargoComponent(cargoType(type)),
                dimensions[0], dimensions[1], dimensions[2]), false);
        return true;
    }

    public static String cargoType(int type) {
        return type >= 0 && type < CARGO_TYPES.length ? CARGO_TYPES[type] : "稀有";
    }

    public static int[] dimensions(int type, int size) {
        if (type < 0 || type >= CARGO_TYPE_COUNT || size < 0) return null;
        var specifications = CargoServices.specifications().specifications();
        if (size >= specifications.size()) return null;
        CargoSpecification specification = specifications.get(size);
        return specification.dimensions();
    }
}
