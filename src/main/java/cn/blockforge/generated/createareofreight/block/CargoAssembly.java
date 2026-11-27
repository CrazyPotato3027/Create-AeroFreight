// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.block;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.CargoIndexService;
import cn.blockforge.generated.createareofreight.application.cargo.PhysicalCargoService;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.CargoTemplateService;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.ExternalNbtTemplate;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

import java.util.List;
import java.util.UUID;

/** 用 Sable 将货柜方块阵列组装为可移动的物理子世界。 */
public final class CargoAssembly {
    public static final String INITIAL_MODIFIER_SHELLS = "CreateAeroFreightInitialShells";
    public static final String INITIAL_MODIFIER_SHELL_POSITIONS = "CreateAeroFreightShellPositions";

    private CargoAssembly() {
    }

    public static ServerSubLevel place(Level level, BlockPos origin, Player player, int width, int height, int length,
                                       BlockState core, BlockState frame) {
        return place(level, origin, player, width, height, length, core, frame, frame, null);
    }

    public static ServerSubLevel place(Level level, BlockPos origin, Player player, int width, int height, int length,
                                       BlockState core, BlockState frame, String orderId) {
        return place(level, origin, player, width, height, length, core, frame, frame, orderId);
    }

    public static ServerSubLevel place(Level level, BlockPos origin, Player player, int width, int height, int length,
                                       BlockState core, BlockState frame, BlockState shell) {
        return place(level, origin, player, width, height, length, core, frame, shell, null);
    }

    public static ServerSubLevel place(Level level, BlockPos origin, Player player, int width, int height, int length,
                                       BlockState core, BlockState frame, BlockState shell, String orderId) {
        return placeTemplate(level, origin, player, width, height, length, core, orderId, "", true, null);
    }

    /**
     * 组装前已经完成占位检查时使用，避免订单路径再次扫描同一整块货物体积。
     * Sable 的组装流程会负责最终的方块移除与同步，因此初始写入不触发邻居更新。
     */
    public static ServerSubLevel placePrepared(Level level, BlockPos origin, Player player, int width, int height,
                                               int length, BlockState core, BlockState frame, BlockState shell,
                                               String orderId) {
        return placePrepared(level, origin, player, width, height, length, core, frame, shell, orderId, "");
    }

    public static ServerSubLevel placePrepared(Level level, BlockPos origin, Player player, int width, int height,
                                               int length, BlockState core, BlockState frame, BlockState shell,
                                               String orderId, String cargoTemplate) {
        return placeTemplate(level, origin, player, width, height, length, core, orderId, cargoTemplate, false, null);
    }

    public static ServerSubLevel placePreparedModifier(Level level, BlockPos origin, Player player,
                                                        ModifierOrderSnapshot snapshot, String orderId) {
        if (!snapshot.isValidCombination()) return null;
        ModifierOrderSnapshot.Attributes attributes = snapshot.attributes();
        BlockState shell = ModifierCargoShellBlock.applyProfiles(
                GeneratedMod.MODIFIER_CARGO_SHELL.get().defaultBlockState(), attributes.friction(),
                attributes.mass(), attributes.elasticity(), attributes.strength());
        ServerSubLevel cargo = placeTemplate(level, origin, player, attributes.width(), attributes.height(), attributes.length(),
                shell, orderId, attributes.templateName(), false, attributes);
        if (cargo != null) {
            net.minecraft.nbt.CompoundTag userData = cargo.getUserDataTag();
            if (userData == null) {
                userData = new net.minecraft.nbt.CompoundTag();
                cargo.setUserDataTag(userData);
            }
            userData.putString("CreateAeroFreightModifierData", snapshot.encode());
            CargoIndexService.refresh(cargo);
        }
        return cargo;
    }

    private static ServerSubLevel placeTemplate(Level level, BlockPos origin, Player player, int width, int height, int length,
                                        BlockState core, String orderId,
                                        String cargoTemplate, boolean validatePlacement,
                                        ModifierOrderSnapshot.Attributes modifierAttributes) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        ExternalNbtTemplate.Loaded loaded = modifierAttributes == null
                ? CargoTemplateService.load(cargoTemplate, width, height, length,
                serverLevel.registryAccess().lookupOrThrow(Registries.BLOCK))
                : CargoTemplateService.loadModifier(cargoTemplate, width, height, length,
                serverLevel.registryAccess().lookupOrThrow(Registries.BLOCK));
        if (loaded == null) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_template_invalid"), false);
            return null;
        }
        if (validatePlacement && !canPlace(level, origin, core.getBlock(), loaded)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_space_blocked"), false);
            return null;
        }
        List<BlockPos> blocks = loaded.metadata().occupied().stream().map(origin::offset).toList();
        BoundingBox placementBounds = new BoundingBox(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + width - 1, origin.getY() + height - 1, origin.getZ() + length - 1);
        StructurePlaceSettings settings = new StructurePlaceSettings().setBoundingBox(placementBounds)
                .setIgnoreEntities(true).setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        settings.addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        if (!loaded.template().placeInWorld(serverLevel, origin, origin, settings, serverLevel.random, Block.UPDATE_NONE)) {
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_template_invalid"), false);
            return null;
        }
        BlockState modifierProfileShell = modifierAttributes == null ? null
                : ModifierCargoShellBlock.applyProfiles(
                GeneratedMod.MODIFIER_CARGO_SHELL.get().defaultBlockState(), modifierAttributes.friction(),
                modifierAttributes.mass(), modifierAttributes.elasticity(), modifierAttributes.strength());
        for (BlockPos local : loaded.metadata().occupied()) {
            BlockPos position = origin.offset(local);
            BlockState placed = serverLevel.getBlockState(position);
            // 所有货柜外壳都只显示整个货柜的外轮廓。词条货柜还需要把模板中的外壳占位符
            // 替换为带物理词条的外壳；内部机械框架等其它方块保持原样。
            if (!(placed.getBlock() instanceof CargoShellBlock)) continue;
            BlockState baseShell = modifierProfileShell == null ? placed : modifierProfileShell;
            BlockState visibleShell = CargoShellBlock.withAssemblyFlags(baseShell,
                    local.getZ() == 0, local.getX() == width - 1, local.getZ() == length - 1,
                    local.getX() == 0, local.getY() == height - 1, local.getY() == 0);
            if (!visibleShell.equals(placed)) {
                serverLevel.setBlock(position, visibleShell, Block.UPDATE_NONE);
            }
        }
        blocks = blocks.stream().filter(position -> !serverLevel.getBlockState(position).isAir()).toList();
        List<BlockPos> initialModifierShellPositions = modifierAttributes == null ? List.of() : blocks.stream()
                .filter(position -> serverLevel.getBlockState(position).getBlock() instanceof ModifierCargoShellBlock)
                .map(BlockPos::immutable)
                .toList();
        if (blocks.isEmpty()) {
            clearPlacedBlocks(serverLevel, blocks);
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_template_invalid"), false);
            return null;
        }

        // 机械动力蓝图允许在模板包围盒的最小角保留空气。Sable 的组装锚点只需要是
        // 本次参与组装的有效方块，因此从实际放置结果中选择第一个带碰撞体的方块，
        // 不再强制要求模板局部坐标 0,0,0 必须有方块。
        BlockPos assemblyAnchor = blocks.stream()
                .filter(position -> !serverLevel.getBlockState(position)
                        .getCollisionShape(serverLevel, position).isEmpty())
                .findFirst().orElse(null);
        if (assemblyAnchor == null) {
            clearPlacedBlocks(serverLevel, blocks);
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_template_invalid"), false);
            return null;
        }

        ServerSubLevel subLevel = null;
        try {
            CompoundTag originalBlocks = modifierAttributes == null && orderId != null && !orderId.isEmpty()
                    ? PhysicalCargoService.captureOriginalBlocks(serverLevel, assemblyAnchor, blocks) : null;
            BoundingBox3i bounds = new BoundingBox3i(origin,
                    origin.offset(width - 1, height - 1, length - 1));
            subLevel = SubLevelAssemblyHelper.assembleBlocks(serverLevel, assemblyAnchor, blocks, bounds);
            if (subLevel == null || subLevel.isRemoved()) {
                clearPlacedBlocks(serverLevel, blocks);
                player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_physics_failed"), false);
                return null;
            }
            subLevel.setName("Create: AeroFreight Cargo");
            if (orderId != null && !orderId.isEmpty()) {
                // 新建子世界的用户数据可能尚未初始化，必须先创建 CompoundTag 再写入订单号。
                net.minecraft.nbt.CompoundTag userData = subLevel.getUserDataTag();
                if (userData == null) {
                    userData = new net.minecraft.nbt.CompoundTag();
                    subLevel.setUserDataTag(userData);
                }
                userData.putString(CargoIndexService.ORDER_ID, orderId);
                if (originalBlocks != null) {
                    userData.put(PhysicalCargoService.ORIGINAL_CARGO_BLOCKS, originalBlocks);
                    userData.putBoolean(PhysicalCargoService.REQUIRE_INTACT_CARGO, !loaded.bundledCargo());
                }
                if (!orderId.equals(subLevel.getUserDataTag().getString(CargoIndexService.ORDER_ID))) {
                    throw new IllegalStateException("Cargo order metadata was not persisted");
                }
            }
            if (modifierAttributes != null) {
                net.minecraft.nbt.CompoundTag userData = subLevel.getUserDataTag();
                if (userData == null) {
                    userData = new net.minecraft.nbt.CompoundTag();
                    subLevel.setUserDataTag(userData);
                }
                // EmbeddedPlotLevelAccessor 使用相对 plot 中心的局部坐标。组装时 plot 中心
                // 对应 assemblyAnchor，因此持久化这些局部位置即可在卸载、重载或 plot 搬迁后
                // 精确核对原始外壳，无需在交货时遍历整个包围盒。
                long[] shellPositions = initialModifierShellPositions.stream()
                        .mapToLong(position -> new BlockPos(
                                position.getX() - assemblyAnchor.getX(),
                                position.getY() - assemblyAnchor.getY(),
                                position.getZ() - assemblyAnchor.getZ()).asLong())
                        .toArray();
                userData.putInt(INITIAL_MODIFIER_SHELLS, shellPositions.length);
                userData.putLongArray(INITIAL_MODIFIER_SHELL_POSITIONS, shellPositions);
            }
            CargoIndexService.register(subLevel);
            serverLevel.playSound(null, origin, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.BLOCKS, 0.8f, 0.85f);
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_assembled",
                    width, height, length), false);
            return subLevel;
        } catch (RuntimeException exception) {
            if (subLevel != null && !subLevel.isRemoved()) {
                CargoIndexService.markForDeletion(serverLevel, subLevel.getUniqueId());
                SubLevelContainer container = SubLevelContainer.getContainer(serverLevel);
                if (container != null) {
                    container.removeSubLevel(subLevel, SubLevelRemovalReason.REMOVED);
                    CargoIndexService.completeConfirmedDeletion(
                            serverLevel.getServer(), subLevel.getUniqueId().toString());
                }
            }
            clearPlacedBlocks(serverLevel, blocks);
            player.displayClientMessage(Component.translatable("message.create_aerofreight.cargo_physics_failed"), false);
            return null;
        }
    }

    /** 一次写入完整订单身份，再同步索引，避免分步刷新留下缺失字段。 */
    public static void tagOrderIdentity(ServerSubLevel cargo, String orderId, UUID owner,
                                        String cargoType, long acceptedAt) {
        if (cargo == null || orderId == null || orderId.isBlank() || owner == null
                || cargoType == null || cargoType.isBlank()) return;
        net.minecraft.nbt.CompoundTag userData = cargo.getUserDataTag();
        if (userData == null) {
            userData = new net.minecraft.nbt.CompoundTag();
            cargo.setUserDataTag(userData);
        }
        userData.putString(CargoIndexService.ORDER_ID, orderId);
        userData.putUUID(CargoIndexService.ORDER_OWNER, owner);
        userData.putString(CargoIndexService.CARGO_TYPE, cargoType);
        userData.putLong(CargoIndexService.ACCEPTED_AT, Math.max(0L, acceptedAt));
        CargoIndexService.refresh(cargo);
    }
    public static void tagCargoType(ServerSubLevel cargo, String cargoType) {
        if (cargo == null || cargoType == null || cargoType.isBlank()) return;
        net.minecraft.nbt.CompoundTag userData = cargo.getUserDataTag();
        if (userData == null) {
            userData = new net.minecraft.nbt.CompoundTag();
            cargo.setUserDataTag(userData);
        }
        userData.putString(CargoIndexService.CARGO_TYPE, cargoType);
        CargoIndexService.refresh(cargo);
    }

    private static void clearPlacedBlocks(ServerLevel level, List<BlockPos> blocks) {
        for (BlockPos blockPos : blocks) {
            level.removeBlock(blockPos, false);
        }
    }

    public static boolean canPlace(Level level, BlockPos origin, int width, int height, int length, Block core) {
        return canPlace(level, origin, width, height, length, core, "");
    }

    public static boolean canPlace(Level level, BlockPos origin, int width, int height, int length,
                                   Block core, String cargoTemplate) {
        if (!(level instanceof ServerLevel serverLevel)) return false;
        ExternalNbtTemplate.Loaded loaded = CargoTemplateService.load(cargoTemplate, width, height, length,
                serverLevel.registryAccess().lookupOrThrow(Registries.BLOCK));
        return loaded != null && canPlace(level, origin, core, loaded);
    }

    /** 在平台筛选前单独校验模板，使模板错误不会被误报为平台空间不足。 */
    public static boolean hasValidTemplate(ServerLevel level, int width, int height, int length,
                                           String cargoTemplate) {
        return CargoTemplateService.load(cargoTemplate, width, height, length,
                level.registryAccess().lookupOrThrow(Registries.BLOCK)) != null;
    }

    public static boolean hasValidModifierTemplate(ServerLevel level, ModifierOrderSnapshot snapshot) {
        if (snapshot == null || !snapshot.isValidCombination()) return false;
        ModifierOrderSnapshot.Attributes attributes = snapshot.attributes();
        return CargoTemplateService.loadModifier(attributes.templateName(), attributes.width(), attributes.height(),
                attributes.length(), level.registryAccess().lookupOrThrow(Registries.BLOCK)) != null;
    }

    public static boolean canPlaceModifier(ServerLevel level, BlockPos origin, ModifierOrderSnapshot snapshot) {
        ModifierOrderSnapshot.Attributes attributes = snapshot.attributes();
        ExternalNbtTemplate.Loaded loaded = CargoTemplateService.loadModifier(attributes.templateName(),
                attributes.width(), attributes.height(), attributes.length(),
                level.registryAccess().lookupOrThrow(Registries.BLOCK));
        return loaded != null && canPlace(level, origin, GeneratedMod.MODIFIER_CARGO_SHELL.get(), loaded);
    }

    private static boolean canPlace(Level level, BlockPos origin, Block core, ExternalNbtTemplate.Loaded loaded) {
        for (BlockPos local : loaded.metadata().occupied()) {
            BlockPos pos = origin.offset(local);
            if (local.equals(BlockPos.ZERO) && level.getBlockState(pos).is(core)) continue;
            if (!level.getBlockState(pos).canBeReplaced()) return false;
        }
        return true;
    }
}
