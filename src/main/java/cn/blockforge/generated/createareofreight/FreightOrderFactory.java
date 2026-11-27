// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight;

import cn.blockforge.generated.createareofreight.api.cargo.CargoRewardProfile;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.api.event.AnimalOrderRequirement;
import cn.blockforge.generated.createareofreight.api.order.OrderIntroductionVariableContext;
import cn.blockforge.generated.createareofreight.application.order.FreightOrderRules;
import cn.blockforge.generated.createareofreight.application.order.RouteOrderPath;
import cn.blockforge.generated.createareofreight.infrastructure.config.OrderIntroductionConfig;
import cn.blockforge.generated.createareofreight.modifier.ModifierOrderSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.function.Predicate;

/** Creates immutable pending-order snapshots; SavedData classes only decide when and where to add them. */
public final class FreightOrderFactory {
    private static final int ORDER_NUMBER_COUNT = 9000;

    private FreightOrderFactory() {
    }

    public static StationWorldData.FreightOrder createAnimal(ServerLevel level, BlockPos source, BlockPos destination,
                                                              FreightOrdersConfig.OrderTemplate template,
                                                              AnimalOrderRequirement requirement) {
        return createAnimal(level, source, destination, template, requirement, id -> false);
    }

    static StationWorldData.FreightOrder createAnimal(ServerLevel level, BlockPos source, BlockPos destination,
                                                     FreightOrdersConfig.OrderTemplate template,
                                                     AnimalOrderRequirement requirement, Predicate<String> inUse) {
        double distance = Math.hypot(destination.getX() - (double) source.getX(), destination.getZ() - (double) source.getZ());
        return createPlayer(level, source, destination, requirement.cageWidth(), requirement.cageHeight(),
                requirement.cageWidth(), template, OrderTemplateSource.ANIMAL, "", distance, null, 0, inUse)
                .withAnimalRequirement(requirement);
    }

    public static StationWorldData.FreightOrder createPlayer(
            ServerLevel level, BlockPos source, BlockPos destination,
            int width, int height, int length, FreightOrdersConfig.OrderTemplate template,
            OrderTemplateSource templateSource, String selectedCargoTemplate) {
        double distance = Math.hypot(destination.getX() - (double) source.getX(), destination.getZ() - (double) source.getZ());
        return createPlayer(level, source, destination, width, height, length, template, templateSource,
                selectedCargoTemplate, distance, null, 0, id -> false);
    }

    public static StationWorldData.FreightOrder createRoute(ServerLevel level, RouteOrderPath path, double distance,
            FreightOrdersConfig.OrderTemplate template, FreightOrdersConfig.ResolvedCargoTemplate cargo, long timeLimitTicks) {
        return createRoute(level, path, distance, template, cargo, timeLimitTicks, id -> false);
    }

    static StationWorldData.FreightOrder createRoute(ServerLevel level, RouteOrderPath path, double distance,
            FreightOrdersConfig.OrderTemplate template, FreightOrdersConfig.ResolvedCargoTemplate cargo,
            long timeLimitTicks, Predicate<String> inUse) {
        return createPlayer(level, path.stops().getFirst(), path.stops().getLast(), cargo.width(), cargo.height(),
                cargo.length(), template, OrderTemplateSource.STATION_ROUTE, cargo.file(), distance, path, timeLimitTicks, inUse);
    }

    private static StationWorldData.FreightOrder createPlayer(ServerLevel level, BlockPos source, BlockPos destination,
            int width, int height, int length, FreightOrdersConfig.OrderTemplate template,
            OrderTemplateSource templateSource, String selectedCargoTemplate, double distance, RouteOrderPath path,
            long configuredTimeLimit, Predicate<String> inUse) {
        int distanceBlocks = Math.max(1, (int) Math.ceil(distance));
        int normalizedWidth = Math.max(1, width);
        int normalizedHeight = Math.max(1, height);
        int normalizedLength = Math.max(1, length);
        int weight = CargoRewardProfile.forDimensions(
                normalizedWidth, normalizedHeight, normalizedLength).orderWeight();
        int rewardScalePercent = FreightOrderRules.rewardScalePercent(distance);
        int calculatedPayout = FreightOrderRules.scaledPayout(
                24L + distanceBlocks / 2L + (long) weight * 12L, rewardScalePercent);
        int payout = template.payout() > 0 ? template.payout() : calculatedPayout;
        boolean express = template.resolveExpress(level.random);
        long timeLimitTicks = express ? configuredTimeLimit > 0 ? configuredTimeLimit : FreightOrderRules.timeLimitTicks(distanceBlocks) : 0L;
        boolean animal = templateSource == OrderTemplateSource.ANIMAL;
        String cargoType = animal ? "畜产" : template.resolveCargoType(level.random);
        String id = shortOrderId(level, path != null ? "RFR-" : animal ? "AFR-" : "PFR-", inUse);
        String destinationName = FreightOrderRules.destinationName(level, destination);
        long rewardSeed = level.random.nextLong();
        long introductionSeed = level.random.nextLong();
        String rewardPool = template.resolveRewardPool(cargoType, level.random);
        OrderRewardOptions options = template.rewardOptions();
        OrderIntroduction introduction = resolveIntroduction(level, new OrderIntroductionVariableContext(
                id, template.id(), templateSource, express ? "express" : "normal", express, cargoType,
                selectedCargoTemplate, normalizedWidth, normalizedHeight, normalizedLength, weight,
                distanceBlocks, rewardPool, rewardScalePercent, payout, timeLimitTicks,
                options.generalEnabled(), options.specialEnabled(), options.experienceEnabled(),
                level.dimension().location(), source, destination, destinationName), introductionSeed, template);
        return new StationWorldData.FreightOrder(id, cargoType, express, distanceBlocks, weight,
                normalizedWidth, normalizedHeight, normalizedLength, payout, timeLimitTicks,
                level.getGameTime(), destination, -1, destinationName, rewardScalePercent, rewardSeed,
                false, selectedCargoTemplate, rewardPool, introduction, template.id(), templateSource)
                .withRewardOptions(options).withRoutePath(path).quoteEconomy(level, source);
    }

    private static String shortOrderId(ServerLevel level, String prefix, Predicate<String> inUse) {
        int start = level.random.nextInt(ORDER_NUMBER_COUNT);
        for (int offset = 0; offset < ORDER_NUMBER_COUNT; offset++) {
            String id = prefix + (1000 + (start + offset) % ORDER_NUMBER_COUNT);
            if (!inUse.test(id)) return id;
        }
        throw new IllegalStateException("No order numbers available for " + prefix);
    }

    public static StationWorldData.FreightOrder createWild(
            ServerLevel level, BlockPos origin, BlockPos destination,
            FreightOrdersConfig.OrderTemplate template, FreightOrdersConfig.ResolvedCargoTemplate cargo) {
        int width = Math.max(1, cargo.width());
        int height = Math.max(1, cargo.height());
        int length = Math.max(1, cargo.length());
        int weight = CargoRewardProfile.forDimensions(width, height, length).orderWeight();
        int dx = destination.getX() - origin.getX();
        int dz = destination.getZ() - origin.getZ();
        int distanceBlocks = FreightOrderRules.horizontalDistanceBlocks(dx, dz);
        boolean express = template.resolveExpress(level.random);
        int rewardScalePercent = FreightOrderRules.rewardScalePercent(dx, dz);
        int calculatedPayout = FreightOrderRules.scaledPayout(
                18L + distanceBlocks / 2L + (long) weight * 12L, rewardScalePercent);
        int payout = template.payout() > 0 ? template.payout() : calculatedPayout;
        long timeLimitTicks = express ? FreightOrderRules.timeLimitTicks(distanceBlocks) : 0L;
        String id = shortOrderId(level, "FRT-", candidate -> false);
        String cargoType = template.resolveCargoType(level.random);
        String destinationName = FreightOrderRules.destinationName(level, destination);
        long rewardSeed = level.random.nextLong();
        long introductionSeed = level.random.nextLong();
        String rewardPool = template.resolveRewardPool(cargoType, level.random);
        OrderRewardOptions options = template.rewardOptions();
        OrderIntroduction introduction = resolveIntroduction(level, new OrderIntroductionVariableContext(
                id, template.id(), OrderTemplateSource.NORMAL, express ? "express" : "normal", express, cargoType,
                cargo.file(), width, height, length, weight, distanceBlocks, rewardPool, rewardScalePercent,
                payout, timeLimitTicks, options.generalEnabled(), options.specialEnabled(), options.experienceEnabled(),
                level.dimension().location(), origin, destination, destinationName), introductionSeed, template);
        return new StationWorldData.FreightOrder(id, cargoType, express, distanceBlocks,
                weight, width, height, length, payout, timeLimitTicks, level.getGameTime(), destination, -1,
                destinationName, rewardScalePercent, rewardSeed, false, cargo.file(),
                rewardPool, introduction, template.id(), OrderTemplateSource.NORMAL).withRewardOptions(options).quoteEconomy(level, origin);
    }

    public static StationWorldData.FreightOrder createModifier(
            ServerLevel level, BlockPos source, BlockPos destination, ModifierOrderSnapshot snapshot) {
        ModifierOrderSnapshot confirmed = snapshot.confirm();
        ModifierOrderSnapshot.Attributes attributes = confirmed.attributes();
        int dx = destination.getX() - source.getX();
        int dz = destination.getZ() - source.getZ();
        int distanceBlocks = FreightOrderRules.horizontalDistanceBlocks(dx, dz);
        int distanceScale = FreightOrderRules.rewardScalePercent(dx, dz);
        int rewardScale = Math.max(10, Math.min(300,
                (int) Math.round(distanceScale * attributes.rewardScalePercent() / 100.0D)));
        int weight = switch (attributes.mass()) {
            case "extreme_light" -> Math.max(1, attributes.width() - 3);
            case "ultralight" -> Math.max(1, attributes.width() - 2);
            case "light" -> Math.max(1, attributes.width() - 1);
            case "heavy" -> attributes.width() + 2;
            case "ultraheavy" -> attributes.width() + 4;
            default -> attributes.width();
        };
        boolean express = attributes.express();
        long baseTime = FreightOrderRules.timeLimitTicks(distanceBlocks);
        long timeLimit = express ? Math.max(20L,
                Math.round(baseTime * attributes.deadlineMultiplier())) : 0L;
        int payout = FreightOrderRules.scaledPayout(
                24L + distanceBlocks / 2L + (long) weight * 12L, rewardScale);
        String id = shortOrderId(level, "MFR-", candidate -> false);
        long rewardSeed = level.random.nextLong();
        String destinationName = FreightOrderRules.destinationName(level, destination);
        OrderRewardOptions options = ModifierOrderConfig.rewardOptions();
        OrderIntroduction introduction = resolveIntroduction(level, new OrderIntroductionVariableContext(
                id, attributes.templateName(), OrderTemplateSource.MODIFIER, attributes.displayOrderType(),
                express, "词条货物", attributes.templateName(), attributes.width(), attributes.height(),
                attributes.length(), weight, distanceBlocks, attributes.rewardPool(), rewardScale, payout, timeLimit,
                options.generalEnabled(), options.specialEnabled(), options.experienceEnabled(),
                level.dimension().location(), source, destination, destinationName), level.random.nextLong(), null);
        return new StationWorldData.FreightOrder(id, "词条货物",
                express, distanceBlocks, weight, attributes.width(), attributes.height(), attributes.length(),
                payout, timeLimit, level.getGameTime(), destination, -1, destinationName,
                rewardScale, rewardSeed, false, attributes.templateName(), "词条货物", introduction,
                attributes.templateName(), OrderTemplateSource.MODIFIER)
                .withModifierData(confirmed.encode()).withRewardOptions(options).quoteEconomy(level, source);
    }

    static OrderIntroduction resolveIntroduction(ServerLevel level, OrderIntroductionVariableContext context,
                                                  long seed, FreightOrdersConfig.OrderTemplate template) {
        boolean locked = template != null && template.introductionLocked();
        return withDestinationAnnouncement(level, context.destination(), OrderIntroductionConfig.resolve(context, seed,
                locked ? template.introductionTemplate() : "", locked ? template.introductionContent() : ""));
    }

    private static OrderIntroduction withDestinationAnnouncement(ServerLevel level, BlockPos destination,
                                                                  OrderIntroduction introduction) {
        PlayerStationData stations = PlayerStationData.get(level);
        if (stations.stationAt(destination) == null) return introduction;
        String announcement = PlayerStationAnnouncementConfig.publishableText(stations.announcementAt(destination));
        if (announcement.isBlank()) return introduction;
        String stationName = stations.stationOwnerName(level, destination) + "的配送站";
        return introduction.withDestinationStationAnnouncement(stationName, announcement);
    }
}
