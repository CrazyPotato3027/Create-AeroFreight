// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import com.mojang.logging.LogUtils;
import com.simibubi.create.AllBlockEntityTypes;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.createmod.ponder.api.level.PonderLevel;
import org.slf4j.Logger;

/** 将货运燃烧室视觉包装器安装到 Create/Flywheel 的 Blaze Burner 类型。 */
public final class BlazeBurnerFreightVisualRegistration {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean registered;

    private BlazeBurnerFreightVisualRegistration() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        try {
            // PartialModel entries must exist before Flywheel's model registration event.
            BlazeBurnerFreightVisual.initializeModels();
            SimpleBlockEntityVisualizer.builder(AllBlockEntityTypes.HEATER.get())
                    .factory(BlazeBurnerFreightVisual::new)
                    // PonderLevel does not create this Flywheel visual. Keeping vanilla rendering enabled
                    // there lets the BlazeBurnerRenderer mixin draw the native blaze and freight headset.
                    .skipVanillaRender(blockEntity -> !(blockEntity.getLevel() instanceof PonderLevel))
                    .apply();
            LOGGER.info("[CreateAeroFreight] Registered Flywheel BlazeBurner freight visual");
        } catch (RuntimeException exception) {
            LOGGER.error("[CreateAeroFreight] Failed to register Flywheel BlazeBurner freight visual", exception);
        }
    }
}
