// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.application.order;

import cn.blockforge.generated.createareofreight.FreightOrdersConfig;
import cn.blockforge.generated.createareofreight.CargoPlacementConfig;
import cn.blockforge.generated.createareofreight.api.cargo.CargoSpecification;
import cn.blockforge.generated.createareofreight.bootstrap.CargoServices;
import cn.blockforge.generated.createareofreight.infrastructure.minecraft.CargoTemplateService;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/** Resolves one cargo file and its dimensions exactly once when an order is generated. */
public final class CargoTemplateResolver {
    private CargoTemplateResolver() {
    }

    public static FreightOrdersConfig.ResolvedCargoTemplate resolve(
            FreightOrdersConfig.OrderTemplate template, RandomSource random, int[] fallback) {
        return resolve(template, random, fallback, file -> true);
    }

    public static boolean canResolve(FreightOrdersConfig.OrderTemplate template, Predicate<String> allowed, int[] fallback) {
        if (!template.cargoTemplates().isEmpty())
            return template.cargoTemplates().stream().anyMatch(candidate -> allowed.test(candidate.file()));
        if (!template.cargoTemplate().isBlank()) return allowed.test(template.cargoTemplate());
        if (!template.randomSize()) return allowsSize(allowed, template.width(), template.height(), template.length());
        if (fallback != null && fallback.length >= 3) return allowsSize(allowed, fallback[0], fallback[1], fallback[2]);
        var specifications = CargoServices.specifications().randomOrderSpecifications();
        return specifications.isEmpty() ? allowsSize(allowed, 1, 1, 1)
                : specifications.stream().anyMatch(spec -> allowsSize(allowed, spec.width(), spec.height(), spec.length()));
    }

    public static FreightOrdersConfig.ResolvedCargoTemplate resolve(
            FreightOrdersConfig.OrderTemplate template, RandomSource random, int[] fallback, Predicate<String> allowed) {
        return resolve(template, random, fallback, allowed, cargo -> true);
    }

    public static FreightOrdersConfig.ResolvedCargoTemplate resolve(
            FreightOrdersConfig.OrderTemplate template, RandomSource random, int[] fallback, Predicate<String> allowed,
            Predicate<FreightOrdersConfig.ResolvedCargoTemplate> fits) {
        if (!template.cargoTemplates().isEmpty()) {
            FreightOrdersConfig.CargoTemplateCandidate selected = WeightedSelector.select(
                    template.cargoTemplates().stream().filter(candidate -> allowed.test(candidate.file())
                            && fits.test(resolved(candidate))).toList(),
                    FreightOrdersConfig.CargoTemplateCandidate::weight,
                    random::nextDouble);
            return selected == null ? null : resolved(selected);
        }
        if (!template.cargoTemplate().isBlank()) {
            if (!allowed.test(template.cargoTemplate())) return null;
            int[] configured = CargoTemplateService.configuredSize(template.cargoTemplate());
            if (configured != null) {
                var cargo = new FreightOrdersConfig.ResolvedCargoTemplate(template.cargoTemplate(), configured[0],
                        configured[1], configured[2]);
                return fits.test(cargo) ? cargo : null;
            }
        }
        if (template.randomSize()) {
            if (fallback != null && fallback.length >= 3) {
                return defaultCargo(allowed, fits, fallback[0], fallback[1], fallback[2]);
            }
            List<CargoSpecification> specifications = CargoServices.specifications().randomOrderSpecifications();
            if (specifications.isEmpty()) return defaultCargo(allowed, fits, 1, 1, 1);
            var eligible = specifications.stream().map(spec -> defaultCargo(allowed, fits, spec.width(), spec.height(), spec.length()))
                    .filter(Objects::nonNull).toList();
            if (eligible.isEmpty()) return null;
            return eligible.get(random.nextInt(eligible.size()));
        }
        return defaultCargo(allowed, fits, template.width(), template.height(), template.length());
    }

    private static FreightOrdersConfig.ResolvedCargoTemplate resolved(FreightOrdersConfig.CargoTemplateCandidate candidate) {
        return new FreightOrdersConfig.ResolvedCargoTemplate(candidate.file(), candidate.width(), candidate.height(), candidate.length());
    }

    private static FreightOrdersConfig.ResolvedCargoTemplate defaultCargo(Predicate<String> allowed,
            Predicate<FreightOrdersConfig.ResolvedCargoTemplate> fits, int width, int height, int length) {
        if (!allowsSize(allowed, width, height, length)) return null;
        var cargo = new FreightOrdersConfig.ResolvedCargoTemplate("", width, height, length);
        return fits.test(cargo) ? cargo : null;
    }

    private static boolean allowsSize(Predicate<String> allowed, int width, int height, int length) {
        return allowed.test(CargoPlacementConfig.normalFile("", width, height, length));
    }
}
