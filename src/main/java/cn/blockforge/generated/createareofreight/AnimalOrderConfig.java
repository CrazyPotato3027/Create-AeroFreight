// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement;
import cn.blockforge.generated.createareofreight.application.order.OrderTemplateParser;
import cn.blockforge.generated.createareofreight.application.order.WeightedSelector;
import cn.blockforge.generated.createareofreight.block.FreightCageLayout;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

public final class AnimalOrderConfig {
    public static final String FILE_NAME = "create_aerofreight-animal-orders-common.toml";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ANIMALS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ORDERS;
    private static final Map<Level, Map<ResourceLocation, SpeciesProbe>> SIZE_CACHE = new WeakHashMap<>();
    private static volatile Settings settings;

    static {
        var builder = new ModConfigSpec.Builder();
        ANIMALS = builder.comment("允许发单的实体。maxQuantity 是单张订单的需求数量上限。",
                        "weight=0 仅排除随机抽取。danger 默认为 1。cage 可指定底面宽度 x 高度。",
                        "示例：minecraft:sheep|weight=1|danger=1|maxQuantity=3")
                .defineListAllowEmpty("animals", List::of, () -> "", value -> value instanceof String);
        ORDERS = builder.comment("生物订单模板。species 为逗号分隔的实体 ID，留空从整个名单随机抽取。",
                        "quantity=0 时在 1 到所选生物的需求上限之间抽取。adultOnly 默认为 false。",
                        "示例：sheep|chance=0.25|species=minecraft:sheep|quantity=2|type=normal|rewardPool=auto")
                .defineListAllowEmpty("orders", List::of, () -> "", value -> value instanceof String);
        SPEC = builder.build();
    }

    private AnimalOrderConfig() {}

    public record CageSize(int width, int height) {
        public CageSize {
            if (!AnimalOrderRequirement.validCage(width, height)) throw new IllegalArgumentException("Invalid cage size");
        }
        @Override public String toString() { return width + "x" + height; }
    }
    public record Species(ResourceLocation id, double weight, double danger, int maxQuantity, CageSize override) {
        public Species {
            if (!Double.isFinite(weight) || weight < 0 || weight > 1_000_000
                    || !Double.isFinite(danger) || danger < 1 || danger > AnimalOrderRequirement.MAX_DANGER_MULTIPLIER
                    || maxQuantity < 1 || maxQuantity > AnimalOrderRequirement.MAX_QUANTITY) {
                throw new IllegalArgumentException("Invalid species settings: " + id);
            }
        }
    }
    public record Template(FreightOrdersConfig.OrderTemplate order, List<ResourceLocation> species, int quantity,
                           boolean adultOnly) {}
    public enum Status { AVAILABLE, BOSS, BOSS_WITHOUT_LEASH, UNSAVABLE, TOO_LARGE, UNKNOWN }
    public record Inspection(Status status, CageSize cage) {}
    private record SpeciesProbe(Inspection size, boolean leashPossible) {}
    private record Settings(List<? extends String> animalRows, List<? extends String> orderRows,
                            Map<ResourceLocation, Species> species, List<Template> templates) {}
    private record Choice(FreightOrdersConfig.OrderTemplate order, Template animal, List<Species> options) {}
    public record Generation(FreightOrdersConfig.OrderTemplate template, AnimalOrderRequirement animal) {}

    public static Species parseSpecies(String line) {
        var fields = fields(line);
        ResourceLocation id = entityId(line.split("\\|", 2)[0].trim());
        String cage = fields.getOrDefault("cage", "");
        CageSize override = null;
        if (!cage.isBlank()) {
            String[] sides = cage.toLowerCase(Locale.ROOT).split("x", -1);
            if (sides.length != 2) throw new IllegalArgumentException("Expected cage WIDTHxHEIGHT: " + id);
            override = new CageSize(Integer.parseInt(sides[0].trim()), Integer.parseInt(sides[1].trim()));
        }
        return new Species(id, Double.parseDouble(fields.getOrDefault("weight", "1")),
                Double.parseDouble(fields.getOrDefault("danger", "1")),
                Integer.parseInt(fields.getOrDefault("maxquantity", "1")), override);
    }

    public static Template parseTemplate(String line) {
        var fields = fields(line);
        var order = OrderTemplateParser.parse(line);
        if (order == null || order.id().length() > 128 || !order.cargoTemplate().isBlank() || !order.cargoTemplates().isEmpty())
            throw new IllegalArgumentException("Invalid animal order template: " + line.split("\\|", 2)[0]);
        String candidates = fields.getOrDefault("species", "");
        List<ResourceLocation> species = candidates.isBlank() ? List.of() :
                java.util.Arrays.stream(candidates.split(",", -1)).map(String::trim).map(AnimalOrderConfig::entityId).distinct().toList();
        int quantity = Integer.parseInt(fields.getOrDefault("quantity", "0"));
        if (quantity < 0 || quantity > AnimalOrderRequirement.MAX_QUANTITY) throw new IllegalArgumentException("Invalid order quantity");
        String adult = fields.getOrDefault("adultonly", "false");
        if (!adult.equalsIgnoreCase("true") && !adult.equalsIgnoreCase("false")) throw new IllegalArgumentException("Invalid adultOnly");
        return new Template(order, species, quantity, Boolean.parseBoolean(adult));
    }

    private static Map<String, String> fields(String row) {
        Map<String, String> result = new LinkedHashMap<>();
        String[] parts = row.split("\\|", -1);
        for (int i = 1; i < parts.length; i++) {
            String[] field = parts[i].split("=", 2);
            if (field.length != 2) throw new IllegalArgumentException("Invalid animal setting: " + parts[i]);
            result.put(field[0].trim().toLowerCase(Locale.ROOT), field[1].trim());
        }
        return result;
    }

    private static ResourceLocation entityId(String text) {
        ResourceLocation id = ResourceLocation.tryParse(text);
        if (id == null || id.getPath().isBlank() || text.length() > 256) throw new IllegalArgumentException("Invalid entity ID: " + text);
        return id;
    }

    public static void validate(List<String> animals, List<String> orders) {
        Map<ResourceLocation, Species> known = new HashMap<>();
        for (String row : animals) {
            Species species = parseSpecies(row);
            if (known.putIfAbsent(species.id(), species) != null) throw new IllegalArgumentException("Duplicate species: " + species.id());
        }
        var ids = new java.util.HashSet<String>();
        for (String row : orders) {
            Template template = parseTemplate(row);
            if (!ids.add(template.order().id())) throw new IllegalArgumentException("Duplicate animal order: " + template.order().id());
        }
    }

    private static Settings settings() {
        var animalRows = ANIMALS.get();
        var orderRows = ORDERS.get();
        Settings current = settings;
        if (current != null && current.animalRows().equals(animalRows) && current.orderRows().equals(orderRows)) return current;
        Map<ResourceLocation, Species> animals = new LinkedHashMap<>();
        List<Template> templates = new ArrayList<>();
        try {
            validate(List.copyOf(animalRows), List.copyOf(orderRows));
            for (String row : animalRows) {
                Species entry = parseSpecies(row);
                animals.put(entry.id(), entry);
            }
            for (String row : orderRows) templates.add(parseTemplate(row));
        } catch (IllegalArgumentException exception) {
            com.mojang.logging.LogUtils.getLogger().warn("Invalid animal order configuration", exception);
            animals.clear();
            templates.clear();
        }
        settings = new Settings(List.copyOf(animalRows), List.copyOf(orderRows),
                java.util.Collections.unmodifiableMap(animals), List.copyOf(templates));
        return settings;
    }

    public static List<FreightOrdersConfig.OrderTemplate> routeTemplates() {
        return SPEC.isLoaded() ? settings().templates().stream().map(Template::order).toList() : List.of();
    }

    public static Generation choose(ServerLevel level, List<FreightOrdersConfig.OrderTemplate> cargo,
                                    Predicate<FreightOrdersConfig.OrderTemplate> eligible) {
        Settings config = settings();
        if (config.templates().isEmpty() || config.species().isEmpty()) {
            var template = FreightOrdersConfig.select(level.random, cargo.stream().filter(eligible).toList());
            return template == null ? null : new Generation(template, null);
        }
        List<Choice> choices = new ArrayList<>();
        for (var template : cargo) if (eligible.test(template)) choices.add(new Choice(template, null, List.of()));
        for (Template template : config.templates()) {
            if (!eligible.test(template.order())) continue;
            List<Species> options = new ArrayList<>();
            boolean fixed = template.species().size() == 1;
            for (Species species : config.species().values()) {
                if (!(fixed || species.weight() > 0) || template.quantity() > species.maxQuantity()
                        || (!template.species().isEmpty() && !template.species().contains(species.id()))) continue;
                options.add(species);
            }
            if (!options.isEmpty()) choices.add(new Choice(template.order(), template, options));
        }
        while (!choices.isEmpty()) {
            Choice choice = WeightedSelector.select(choices, candidate -> candidate.order().chance(), level.random::nextDouble);
            if (choice == null) break;
            if (choice.animal() == null) return new Generation(choice.order(), null);
            // Probe one selected type at a time. Registry-wide spawning or scanning is never needed to issue an order.
            var options = choice.options();
            while (!options.isEmpty()) {
                Species species = options.size() == 1 ? options.getFirst()
                        : WeightedSelector.select(options, Species::weight, level.random::nextDouble);
                if (species == null) break;
                Inspection inspection = inspect(level, species);
                if (inspection.cage() != null) {
                    int amount = choice.animal().quantity();
                    if (amount == 0) amount = 1 + level.random.nextInt(species.maxQuantity());
                    return new Generation(choice.order(), new AnimalOrderRequirement(species.id(), amount,
                            choice.animal().adultOnly(), inspection.cage().width(), inspection.cage().height(), species.danger()));
                }
                options.remove(species);
            }
            choices.remove(choice);
        }
        return null;
    }

    public static Inspection inspect(Level level, Species species) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(species.id()).orElse(null);
        if (type == null || !type.canSerialize() || type == EntityType.PLAYER || type == EntityType.ARMOR_STAND) {
            return new Inspection(Status.UNSAVABLE, null);
        }
        SpeciesProbe probe;
        synchronized (SIZE_CACHE) {
            probe = SIZE_CACHE.computeIfAbsent(level, ignored -> new HashMap<>()).computeIfAbsent(species.id(), ignored -> measure(level, type));
        }
        Inspection measured = probe.size();
        if (type.is(Tags.EntityTypes.BOSSES) && !probe.leashPossible() && measured.status() != Status.UNSAVABLE
                && measured.status() != Status.TOO_LARGE) return new Inspection(Status.BOSS_WITHOUT_LEASH, null);
        CageSize cage = measured.status() == Status.UNKNOWN && species.override() != null ? species.override() : measured.cage();
        Status status = (cage != null || measured.status() == Status.UNKNOWN) && type.is(Tags.EntityTypes.BOSSES)
                ? Status.BOSS : measured.status();
        return new Inspection(status, cage);
    }

    private static SpeciesProbe measure(Level level, EntityType<?> type) {
        try {
            if (!(type.create(level) instanceof LivingEntity entity)) {
                return new SpeciesProbe(new Inspection(Status.UNSAVABLE, null), false);
            }
            // The recommended cage must fit an adult even when the order also accepts juveniles.
            if (entity instanceof AgeableMob ageable) ageable.setAge(0);
            if (entity instanceof Zombie zombie) zombie.setBaby(false);
            entity.setPose(Pose.STANDING);
            entity.refreshDimensions();
            boolean vanilla = BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("minecraft");
            boolean leashPossible = entity instanceof Leashable leash && (!vanilla || leash.canBeLeashed());
            return new SpeciesProbe(measure(entity), leashPossible);
        } catch (RuntimeException | LinkageError exception) {
            return new SpeciesProbe(new Inspection(Status.UNKNOWN, null), true);
        }
    }

    private static Inspection measure(LivingEntity entity) {
        var parts = entity.getParts();
        boolean incompleteParts = entity.isMultipartEntity() && (parts == null || parts.length == 0
                || java.util.Arrays.stream(parts).anyMatch(part -> part == null || part.position().equals(entity.position())));
        var bounds = incompleteParts ? entity.getBoundingBox() : FreightCageLayout.entityBounds(entity);
        for (int width : new int[]{1, 2, 3, 5}) {
            int height = Math.max(1, (int) Math.ceil(bounds.getYsize() - 0.00001));
            if (bounds.getXsize() <= width + 0.00001 && bounds.getZsize() <= width + 0.00001
                    && AnimalOrderRequirement.validCage(width, height)) {
                return incompleteParts ? new Inspection(Status.UNKNOWN, null) : new Inspection(Status.AVAILABLE, new CageSize(width, height));
            }
        }
        return new Inspection(Status.TOO_LARGE, null);
    }
}
