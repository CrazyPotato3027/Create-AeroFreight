// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.cargo;

import cn.blockforge.generated.createareofreight.api.cargo.CargoSpecification;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;

/** 保持注册顺序的默认货物规格目录。 */
public final class DefaultCargoSpecificationCatalog implements CargoSpecificationCatalog {
    private record Dimensions(int width, int height, int length) {}

    private final Map<ResourceLocation, CargoSpecification> byId = new LinkedHashMap<>();
    private final Map<Dimensions, CargoSpecification> byDimensions = new LinkedHashMap<>();
    private volatile List<CargoSpecification> snapshot = List.of();
    private volatile List<CargoSpecification> randomOrderSnapshot = List.of();
    private volatile Set<Block> recognizedBlocks;

    @Override
    public synchronized void register(CargoSpecification specification) {
        Objects.requireNonNull(specification, "specification");
        Dimensions dimensions = new Dimensions(specification.width(), specification.height(), specification.length());
        if (byId.containsKey(specification.id())) {
            throw new IllegalArgumentException("重复的货物规格 ID: " + specification.id());
        }
        if (byDimensions.containsKey(dimensions)) {
            throw new IllegalArgumentException("重复的货物规格尺寸: " + specification.width() + "x"
                    + specification.height() + "x" + specification.length());
        }
        byId.put(specification.id(), specification);
        byDimensions.put(dimensions, specification);
        snapshot = List.copyOf(byId.values());
        randomOrderSnapshot = snapshot.stream().filter(CargoSpecification::randomOrderEligible).toList();
        recognizedBlocks = null;
    }

    @Override
    public Optional<CargoSpecification> find(ResourceLocation id) {
        synchronized (this) {
            return Optional.ofNullable(byId.get(Objects.requireNonNull(id, "id")));
        }
    }

    @Override
    public Optional<CargoSpecification> find(int width, int height, int length) {
        synchronized (this) {
            return Optional.ofNullable(byDimensions.get(new Dimensions(width, height, length)));
        }
    }

    @Override
    public CargoSpecification resolveOrLegacy(int width, int height, int length) {
        Optional<CargoSpecification> exact = find(width, height, length);
        if (exact.isPresent()) return exact.get();
        List<CargoSpecification> current = snapshot;
        if (current.isEmpty()) throw new IllegalStateException("货物规格目录为空");
        int fallbackWidth = width == 1 ? 1 : width == 2 ? 2 : 3;
        return current.stream()
                .filter(specification -> specification.width() == fallbackWidth && specification.randomOrderEligible())
                .findFirst()
                .orElse(current.get(0));
    }

    @Override
    public List<CargoSpecification> specifications() {
        return snapshot;
    }

    @Override
    public List<CargoSpecification> randomOrderSpecifications() {
        return randomOrderSnapshot;
    }

    @Override
    public boolean recognizes(Block block) {
        Objects.requireNonNull(block, "block");
        Set<Block> current = recognizedBlocks;
        if (current == null) {
            synchronized (this) {
                current = recognizedBlocks;
                if (current == null) {
                    HashSet<Block> resolved = new HashSet<>();
                    for (CargoSpecification specification : snapshot) {
                        resolved.add(specification.resolveCoreBlock());
                        resolved.add(specification.resolveShellBlock());
                        specification.compatibleCoreBlocks().forEach(supplier -> resolved.add(supplier.get()));
                    }
                    current = Set.copyOf(resolved);
                    recognizedBlocks = current;
                }
            }
        }
        return current.contains(block);
    }
}
