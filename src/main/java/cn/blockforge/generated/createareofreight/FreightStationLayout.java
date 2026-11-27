// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/** 从 huoting.nbt 提取出的配送站方块布局；运行时不再读取蓝图文件。 */
public final class FreightStationLayout {
    private static final ResourceKey<LootTable> BARREL_LOOT_TABLE = ResourceKey.create(
            Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "chests/freight_station_barrel"));

    public static final int MIN_X_OFFSET = -3;
    public static final int MIN_Y_OFFSET = -1;
    public static final int MIN_Z_OFFSET = -10;
    public static final int MAX_X_OFFSET = 3;
    public static final int MAX_Y_OFFSET = 4;
    public static final int MAX_Z_OFFSET = 6;

    private static final String[] STATES = {
            "minecraft:smooth_stone",
            "create_aerofreight:freight_platform[east=false,south=false,north=true,west=true]",
            "create_aerofreight:freight_platform[east=false,south=false,north=false,west=true]",
            "create_aerofreight:freight_platform[east=false,south=true,north=false,west=true]",
            "create_aerofreight:freight_platform[east=false,south=false,north=true,west=false]",
            "create_aerofreight:freight_platform[east=false,south=false,north=false,west=false]",
            "create_aerofreight:freight_platform[east=false,south=true,north=false,west=false]",
            "create_aerofreight:freight_platform[east=true,south=false,north=true,west=false]",
            "create_aerofreight:freight_platform[east=true,south=false,north=false,west=false]",
            "create_aerofreight:freight_platform[east=true,south=true,north=false,west=false]",
            "minecraft:stone_bricks",
            "create_aerofreight:dispatch_station",
            "minecraft:spruce_slab[waterlogged=false,type=double]",
            "minecraft:oak_slab[waterlogged=false,type=top]",
            "minecraft:spruce_fence_gate[in_wall=false,powered=false,facing=north,open=false]",
            "minecraft:spruce_fence[east=false,waterlogged=false,south=true,north=true,west=false]",
            "minecraft:potted_cactus",
            "minecraft:spruce_stairs[half=bottom,waterlogged=false,shape=straight,facing=east]",
            "minecraft:spruce_slab[waterlogged=false,type=top]",
            "minecraft:lantern[waterlogged=false,hanging=true]",
            "minecraft:spruce_stairs[half=bottom,waterlogged=false,shape=straight,facing=west]",
            "minecraft:spruce_slab[waterlogged=false,type=bottom]",
            "minecraft:barrel[facing=west,open=false]"
    };

    // 每一对是状态索引和连续出现次数，顺序与蓝图 blocks 列表一致。
    private static final int[] STATE_RUNS = {
            0,4, 1,1, 2,11, 3,1, 0,4, 4,1, 5,11, 6,1,
            0,4, 4,1, 5,11, 6,1, 0,4, 4,1, 5,11, 6,1,
            0,4, 4,1, 5,11, 6,1, 0,4, 4,1, 5,11, 6,1,
            0,4, 7,1, 8,11, 9,1, 10,6, 11,1, 10,29,
            12,5, 13,1, 14,1, 15,1, 16,1, 15,1, 17,4,
            18,7, 19,1, 18,7, 20,4, 21,6, 22,3
    };

    // 位置用 x | (y << 3) | (z << 6) 压缩，坐标范围来自蓝图的 7x6x17 尺寸。
    private static final int[] POSITIONS = {
            0,64,128,192,256,320,384,448,512,576,640,704,768,832,896,960,1024,1,65,129,193,257,321,385,449,513,577,641,705,769,833,897,961,1025,2,66,130,194,258,322,386,450,514,578,642,706,770,834,898,962,1026,3,67,131,195,259,323,387,451,515,579,643,707,771,835,899,963,1027,4,68,132,196,260,324,388,452,516,580,644,708,772,836,900,964,1028,5,69,133,197,261,325,389,453,517,581,645,709,773,837,901,965,1029,6,70,134,198,262,326,390,454,518,582,646,710,774,838,902,966,1030,8,72,136,200,9,10,74,12,13,14,78,142,206,16,80,208,17,18,20,21,22,86,214,24,88,152,216,25,26,27,28,29,30,94,158,222,33,34,35,36,37,73,11,144,81,150,32,96,160,224,97,161,225,98,162,226,99,163,227,100,164,228,101,165,229,38,102,166,230,106,170,107,171,108,172,77,141,85
    };
    private static volatile BlockState[] cachedStates;

    private FreightStationLayout() {}

    public static void place(WorldGenLevel level, BlockPos origin, BoundingBox chunkBox, int flags,
                             RandomSource random) {
        BlockState[] states = resolveStates(level);
        int stateRun = 0;
        int runEnd = STATE_RUNS[1];
        for (int i = 0; i < POSITIONS.length; i++) {
            while (i >= runEnd) {
                stateRun += 2;
                runEnd += STATE_RUNS[stateRun + 1];
            }
            int packed = POSITIONS[i];
            BlockPos pos = origin.offset(packed & 7, (packed >> 3) & 7, packed >> 6);
            if (chunkBox.isInside(pos)) {
                BlockState state = states[STATE_RUNS[stateRun]];
                level.setBlock(pos, state, flags);
                if (state.is(Blocks.BARREL)) applyBarrelLoot(level, pos, random);
            }
        }
    }

    private static final String LOOT_ASSIGNED_TAG = "CreateAerofreightLootAssigned";

    private static void applyBarrelLoot(WorldGenLevel level, BlockPos pos, RandomSource random) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof RandomizableContainer container)) {
            // 结构生成阶段通常仍使用 ProtoChunk，直接取方块实体可能尚未创建。
            RandomizableContainer.setBlockEntityLootTable(level, random, pos, BARREL_LOOT_TABLE);
            blockEntity = level.getBlockEntity(pos);
            if (blockEntity != null) {
                blockEntity.getPersistentData().putBoolean(LOOT_ASSIGNED_TAG, true);
                blockEntity.setChanged();
            }
            return;
        }
        // 只给本模组刚生成且尚未标记的木桶设置一次战利品表。
        // 每次 tick 反复调用 setLootTable 会让已经打开的木桶重新获得随机战利品表，造成复制。
        if (container.getLootTable() == null && !blockEntity.getPersistentData().getBoolean(LOOT_ASSIGNED_TAG)) {
            container.setLootTable(BARREL_LOOT_TABLE, pos.asLong());
            blockEntity.getPersistentData().putBoolean(LOOT_ASSIGNED_TAG, true);
            blockEntity.setChanged();
        }
    }

    private static BlockState[] resolveStates(WorldGenLevel level) {
        BlockState[] cached = cachedStates;
        if (cached != null) return cached;
        synchronized (FreightStationLayout.class) {
            cached = cachedStates;
            if (cached != null) return cached;
            cached = parseStates(level);
            cachedStates = cached;
            return cached;
        }
    }

    private static BlockState[] parseStates(WorldGenLevel level) {
        BlockState[] resolved = new BlockState[STATES.length];
        var blocks = level.registryAccess().lookupOrThrow(Registries.BLOCK);
        for (int i = 0; i < STATES.length; i++) {
            try {
                resolved[i] = BlockStateParser.parseForBlock(blocks, STATES[i], false).blockState();
            } catch (CommandSyntaxException exception) {
                throw new IllegalStateException("配送站结构包含无法解析的方块状态: " + STATES[i], exception);
            }
        }
        return resolved;
    }
}
