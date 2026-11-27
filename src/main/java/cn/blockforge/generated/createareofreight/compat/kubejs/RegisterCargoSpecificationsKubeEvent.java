// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.compat.kubejs;

import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.cargo.CargoRewardProfile;
import cn.blockforge.generated.createareofreight.api.cargo.CargoSpecification;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 为 KubeJS 提供链式货物规格构造器。 */
public final class RegisterCargoSpecificationsKubeEvent implements KubeEvent {
    public CargoSpecificationBuilder create(String id, int width, int height, int length,
                                            String coreBlock, String shellBlock) {
        return new CargoSpecificationBuilder(id, width, height, length, coreBlock, shellBlock);
    }

    public void register(String id, int width, int height, int length, String coreBlock,
                         String shellBlock, boolean randomOrderEligible) {
        create(id, width, height, length, coreBlock, shellBlock)
                .randomOrderEligible(randomOrderEligible)
                .register();
    }

    public static final class CargoSpecificationBuilder {
        private final ResourceLocation id;
        private final int width;
        private final int height;
        private final int length;
        private final ResourceLocation coreBlock;
        private final ResourceLocation shellBlock;
        private final List<ResourceLocation> compatibleCoreBlocks = new ArrayList<>();
        private boolean randomOrderEligible;
        private boolean dockingCargo;
        private int rewardUnitScale;
        private int specialtyDrawCount;
        private boolean registered;

        private CargoSpecificationBuilder(String id, int width, int height, int length,
                                          String coreBlock, String shellBlock) {
            this.id = ResourceLocation.parse(id);
            this.width = width;
            this.height = height;
            this.length = length;
            this.coreBlock = ResourceLocation.parse(coreBlock);
            this.shellBlock = ResourceLocation.parse(shellBlock);
            CargoRewardProfile profile = CargoRewardProfile.forDimensions(width, height, length);
            rewardUnitScale = profile.rewardUnitScale();
            specialtyDrawCount = profile.specialtyDrawCount();
        }

        public CargoSpecificationBuilder randomOrderEligible(boolean value) {
            randomOrderEligible = value;
            return this;
        }

        public CargoSpecificationBuilder dockingCargo(boolean value) {
            dockingCargo = value;
            return this;
        }

        public CargoSpecificationBuilder compatibleCore(String blockId) {
            compatibleCoreBlocks.add(ResourceLocation.parse(blockId));
            return this;
        }

        public CargoSpecificationBuilder rewardUnitScale(int value) {
            rewardUnitScale = value;
            return this;
        }

        public CargoSpecificationBuilder specialtyDrawCount(int value) {
            specialtyDrawCount = value;
            return this;
        }

        public void register() {
            if (registered) throw new IllegalStateException("货物规格构造器不能重复注册: " + id);
            registered = true;
            List<Supplier<? extends Block>> compatible = compatibleCoreBlocks.stream()
                    .<Supplier<? extends Block>>map(RegisterCargoSpecificationsKubeEvent::blockSupplier)
                    .toList();
            CreateAeroFreightApi.registerCargoSpecification(new CargoSpecification(
                    id, width, height, length, blockSupplier(coreBlock), blockSupplier(shellBlock),
                    randomOrderEligible, dockingCargo, compatible, rewardUnitScale, specialtyDrawCount));
        }
    }

    private static Supplier<? extends Block> blockSupplier(ResourceLocation id) {
        return () -> BuiltInRegistries.BLOCK.getOptional(id)
                .orElseThrow(() -> new IllegalArgumentException("未知方块 ID: " + id));
    }
}
