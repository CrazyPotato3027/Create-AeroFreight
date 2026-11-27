// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import cn.blockforge.generated.createareofreight.FreightOrdersConfig;
import cn.blockforge.generated.createareofreight.OrderRewardOptions;
import cn.blockforge.generated.createareofreight.api.cargo.CargoSpecification;
import cn.blockforge.generated.createareofreight.api.reward.RewardEntry;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.CargoTemplateService;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Parses one legacy-compatible string order definition into a typed template. */
public final class OrderTemplateParser {
    private OrderTemplateParser() {
    }

    public static FreightOrdersConfig.OrderTemplate parse(String text) {
        if (text == null || text.isBlank()) return null;
        String[] parts = text.split("\\|");
        String id = parts[0].trim();
        if (id.isEmpty()) return null;
        String cargo = "随机";
        String size = "random";
        String rewardPool = "auto";
        Boolean express = null;
        double chance = 0.0D;
        int payout = 0;
        List<RewardEntry> rewards = new ArrayList<>();
        BlockPos destination = null;
        String cargoTemplate = "";
        String cargoTemplatePool = "";
        Integer minimumDestinationDistance = null;
        Integer maximumDestinationDistance = null;
        boolean ticketRefreshDisabled = false;
        boolean introductionLocked = false;
        String introductionTemplate = "";
        String introductionContent = "";
        boolean generalRewards = true;
        boolean specialRewards = true;
        boolean experienceReward = true;
        for (int i = 1; i < parts.length; i++) {
            String part = parts[i].trim();
            int separator = part.indexOf('=');
            if (separator <= 0 || separator >= part.length() - 1) continue;
            String key = part.substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String value = part.substring(separator + 1).trim();
            try {
                switch (key) {
                    case "cargo", "cargotype" -> cargo = value.isEmpty() ? "随机" : value;
                    case "size" -> size = value;
                    case "chance", "weight" -> chance = Double.parseDouble(value);
                    case "type", "ordertype" -> express = parseExpress(value);
                    case "payout", "experience", "xp" -> payout = Math.max(0, Integer.parseInt(value));
                    case "rewardpool", "pool" -> rewardPool = value.isBlank() ? "auto" : value;
                    case "generalrewards" -> generalRewards = parseBoolean(value);
                    case "specialrewards" -> specialRewards = parseBoolean(value);
                    case "experiencereward" -> experienceReward = parseBoolean(value);
                    case "destination", "dest" -> destination = parseDestination(value);
                    case "mindistance", "minimumdistance" -> minimumDestinationDistance = parseDistance(value);
                    case "maxdistance", "maximumdistance" -> maximumDestinationDistance = parseDistance(value);
                    case "template", "nbt", "cargotemplate" -> cargoTemplate = value;
                    case "templates", "nbts", "cargotemplates" -> cargoTemplatePool = value;
                    case "ticketrefreshdisabled", "nonrefreshable", "unrefreshable" ->
                            ticketRefreshDisabled = parseBoolean(value);
                    case "lockintroduction", "introductionlocked" -> introductionLocked = parseBoolean(value);
                    case "introductiontemplate" -> introductionTemplate = value;
                    case "introductioncontent", "introductionvariant" -> introductionContent = value;
                    case "reward", "rewards" -> parseRewards(value, rewards);
                    default -> {
                    }
                }
            } catch (RuntimeException ignored) {
                return null;
            }
        }
        if (!cargoTemplate.isBlank() && !cargoTemplatePool.isBlank()) return null;
        List<FreightOrdersConfig.CargoTemplateCandidate> cargoTemplates = cargoTemplatePool.isBlank()
                ? List.of() : parseCargoTemplates(cargoTemplatePool);
        if (!cargoTemplatePool.isBlank() && cargoTemplates == null) return null;
        int[] dimensions = !cargoTemplates.isEmpty()
                ? new int[]{cargoTemplates.get(0).width(), cargoTemplates.get(0).height(), cargoTemplates.get(0).length()}
                : cargoTemplate.isBlank() ? parseSize(size) : CargoTemplateService.configuredSize(cargoTemplate);
        if (!Double.isFinite(chance) || chance <= 0.0D || chance > 1.0D
                || (!cargoTemplate.isBlank() && dimensions == null)
                || (dimensions == null && !isRandom(size))) return null;
        if (dimensions != null && (dimensions[0] > CargoSpecification.MAX_WIDTH
                || dimensions[1] > CargoSpecification.MAX_HEIGHT
                || dimensions[2] > CargoSpecification.MAX_LENGTH)) return null;
        if (minimumDestinationDistance != null && maximumDestinationDistance != null
                && maximumDestinationDistance <= minimumDestinationDistance) return null;
        if (introductionLocked && (!safeId(introductionTemplate) || !safeId(introductionContent))) return null;
        return new FreightOrdersConfig.OrderTemplate(id, cargo, dimensions == null ? 1 : dimensions[0],
                dimensions == null ? 1 : dimensions[1], dimensions == null ? 1 : dimensions[2],
                cargoTemplates.size() > 1 || dimensions == null && cargoTemplate.isBlank(), express, chance,
                payout, rewardPool, List.copyOf(rewards), destination, cargoTemplate, cargoTemplates,
                minimumDestinationDistance, maximumDestinationDistance, ticketRefreshDisabled,
                introductionLocked, introductionTemplate, introductionContent,
                new OrderRewardOptions(generalRewards, specialRewards, experienceReward));
    }

    private static List<FreightOrdersConfig.CargoTemplateCandidate> parseCargoTemplates(String value) {
        List<FreightOrdersConfig.CargoTemplateCandidate> result = new ArrayList<>();
        Set<String> files = new HashSet<>();
        double totalWeight = 0.0D;
        for (String raw : value.split(",", -1)) {
            int separator = raw.lastIndexOf('@');
            if (separator <= 0 || separator >= raw.length() - 1) return null;
            String file = raw.substring(0, separator).trim();
            double weight;
            try {
                weight = Double.parseDouble(raw.substring(separator + 1).trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
            int[] dimensions = CargoTemplateService.configuredSize(file);
            if (file.isBlank() || !files.add(file.toLowerCase(Locale.ROOT))
                    || !Double.isFinite(weight) || weight <= 0.0D || dimensions == null
                    || dimensions[0] > CargoSpecification.MAX_WIDTH
                    || dimensions[1] > CargoSpecification.MAX_HEIGHT
                    || dimensions[2] > CargoSpecification.MAX_LENGTH) return null;
            totalWeight += weight;
            if (!Double.isFinite(totalWeight)) return null;
            result.add(new FreightOrdersConfig.CargoTemplateCandidate(file, weight, dimensions[0], dimensions[1],
                    dimensions[2]));
        }
        return List.copyOf(result);
    }

    private static Boolean parseExpress(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "normal", "regular", "普通" -> false;
            case "express", "快递" -> true;
            case "random", "随机" -> null;
            default -> throw new IllegalArgumentException("unknown order type");
        };
    }

    private static boolean parseBoolean(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "true", "yes", "1", "是" -> true;
            case "false", "no", "0", "否" -> false;
            default -> throw new IllegalArgumentException("invalid boolean");
        };
    }

    private static boolean safeId(String value) {
        return value != null && value.matches("[A-Za-z0-9_.-]+");
    }

    private static int[] parseSize(String value) {
        if (isRandom(value)) return null;
        String[] dimensions = value.toLowerCase(Locale.ROOT).split("x");
        if (dimensions.length != 3) return null;
        int width = Integer.parseInt(dimensions[0].trim());
        int height = Integer.parseInt(dimensions[1].trim());
        int length = Integer.parseInt(dimensions[2].trim());
        if (width < 1 || width > CargoSpecification.MAX_WIDTH
                || height < 1 || height > CargoSpecification.MAX_HEIGHT
                || length < 1 || length > CargoSpecification.MAX_LENGTH) return null;
        return new int[]{width, height, length};
    }

    private static boolean isRandom(String value) {
        return "random".equalsIgnoreCase(value) || "随机".equals(value);
    }

    private static BlockPos parseDestination(String value) {
        if (value.isEmpty() || "auto".equalsIgnoreCase(value) || "自动".equals(value)) return null;
        String[] coordinates = value.split(",");
        if (coordinates.length != 3) throw new IllegalArgumentException("invalid destination");
        return new BlockPos(Integer.parseInt(coordinates[0].trim()), Integer.parseInt(coordinates[1].trim()),
                Integer.parseInt(coordinates[2].trim()));
    }

    private static Integer parseDistance(String value) {
        if (value.isEmpty() || "auto".equalsIgnoreCase(value) || "自动".equals(value)) return null;
        int distance = Integer.parseInt(value);
        if (distance < 0 || distance > 30_000_000) throw new IllegalArgumentException("invalid distance");
        return distance;
    }

    private static void parseRewards(String value, List<RewardEntry> rewards) {
        if (value.isEmpty()) return;
        for (String rawReward : value.split(",")) {
            int separator = rawReward.lastIndexOf('=');
            if (separator <= 0 || separator >= rawReward.length() - 1)
                throw new IllegalArgumentException("invalid reward");
            ResourceLocation item = ResourceLocation.parse(rawReward.substring(0, separator).trim());
            double amount = Double.parseDouble(rawReward.substring(separator + 1).trim());
            if (!Double.isFinite(amount) || amount <= 0.0D)
                throw new IllegalArgumentException("invalid reward amount");
            rewards.add(new RewardEntry(item.toString(), amount));
        }
    }
}
