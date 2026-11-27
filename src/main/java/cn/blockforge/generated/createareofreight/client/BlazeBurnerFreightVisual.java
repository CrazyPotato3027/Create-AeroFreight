// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.compat.create.BlazeBurnerFreightAccess;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerVisual;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visual.TickableVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import dev.engine_room.flywheel.lib.visual.SimpleTickableVisual;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.function.Consumer;

/**
 * Create/Flywheel 路径下的货运耳机附加层。
 *
 * <p>BlazeBurnerVisual 会在 Flywheel 开启时完全替代普通方块实体渲染器，因此
 * 仅注入 BlazeBurnerRenderer.renderSafe 无法显示耳机。这里复用 Create 原生
 * BlazeBurnerVisual，并使用同一组 headY、旋转中心和可见性规则追加两个实例模型。</p>
 */
public final class BlazeBurnerFreightVisual extends AbstractBlockEntityVisual<BlazeBurnerBlockEntity>
        implements SimpleDynamicVisual, SimpleTickableVisual {
    private static final PartialModel BLUE_MODEL = PartialModel.of(
            ResourceLocation.fromNamespaceAndPath("create_aerofreight", "block/freight_headset_blue"));
    private static final PartialModel BLACK_MODEL = PartialModel.of(
            ResourceLocation.fromNamespaceAndPath("create_aerofreight", "block/freight_headset_black"));

    private final BlazeBurnerVisual nativeVisual;
    private TransformedInstance blueHeadset;
    private TransformedInstance blackHeadset;

    /**
     * Forces the partial model registry entries to be created during client setup.
     * Flywheel collects PartialModel entries during ModelEvent.RegisterAdditional;
     * waiting until the first visual instance would leave these models out of the
     * model/texture bake and make get() return the missing-model fallback.
     */
    public static void initializeModels() {
        BLUE_MODEL.modelLocation();
        BLACK_MODEL.modelLocation();
    }

    public BlazeBurnerFreightVisual(VisualizationContext context, BlazeBurnerBlockEntity blockEntity,
                                     float partialTick) {
        super(context, blockEntity, partialTick);
        this.nativeVisual = new BlazeBurnerVisual(context, blockEntity, partialTick);
        this.updateHeadsetInstances();
        this.animateHeadset(partialTick);
    }

    @Override
    public void tick(TickableVisual.Context context) {
        nativeVisual.tick(context);
    }

    @Override
    public void beginFrame(DynamicVisual.Context context) {
        nativeVisual.beginFrame(context);
        if (isVisible(context.frustum()) && !doDistanceLimitThisFrame(context)) {
            animateHeadset(context.partialTick());
        }
    }

    @Override
    public void updateLight(float partialTick) {
        nativeVisual.updateLight(partialTick);
        int light = computePackedLight();
        if (blueHeadset != null) {
            blueHeadset.light(light);
        }
        if (blackHeadset != null) {
            blackHeadset.light(light);
        }
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        nativeVisual.collectCrumblingInstances(consumer);
        if (blueHeadset != null) {
            consumer.accept(blueHeadset);
        }
        if (blackHeadset != null) {
            consumer.accept(blackHeadset);
        }
    }

    private void updateHeadsetInstances() {
        boolean bound = isBound();
        if (bound) {
            // A visual may be created while a resource reload is still completing.
            // Never pass a null baked model into Flywheel's asynchronous bufferer.
            if (BLUE_MODEL.get() == null || BLACK_MODEL.get() == null) {
                return;
            }
            if (blueHeadset == null) {
                try {
                    blueHeadset = (TransformedInstance) instancerProvider()
                            .instancer(InstanceTypes.TRANSFORMED, Models.partial(BLUE_MODEL))
                            .createInstance();
                } catch (RuntimeException exception) {
                    return;
                }
                blueHeadset.light(computePackedLight());
            }
            if (blackHeadset == null) {
                try {
                    blackHeadset = (TransformedInstance) instancerProvider()
                            .instancer(InstanceTypes.TRANSFORMED, Models.partial(BLACK_MODEL))
                            .createInstance();
                } catch (RuntimeException exception) {
                    return;
                }
                blackHeadset.light(computePackedLight());
            }
        } else {
            if (blueHeadset != null) {
                blueHeadset.delete();
                blueHeadset = null;
            }
            if (blackHeadset != null) {
                blackHeadset.delete();
                blackHeadset = null;
            }
        }
    }

    private void animateHeadset(float partialTicks) {
        updateHeadsetInstances();
        if (blueHeadset == null || blackHeadset == null) {
            return;
        }

        float animation = BlazeBurnerRenderReflection.readLerped(
                blockEntity, "headAnimation", partialTicks) * 0.175F;
        int hashCode = blockEntity.hashCode();
        float time = level.getGameTime() + partialTicks;
        float renderTick = time + (float) (hashCode % 13) * 16.0F;
        float offsetMult = blockEntity.getHeatLevelForRender().isAtLeast(BlazeBurnerBlock.HeatLevel.FADING)
                ? 64.0F : 16.0F;
        float offset = Mth.sin((renderTick / 16.0F) % ((float) (Math.PI * 2))) / offsetMult;
        float headY = offset - animation * 0.75F;
        float horizontalAngle = (float) Math.toRadians(BlazeBurnerRenderReflection.readLerped(
                blockEntity, "headAngle", partialTicks));

        transform(blueHeadset, headY, horizontalAngle);
        transform(blackHeadset, headY, horizontalAngle);
    }

    private void transform(TransformedInstance instance, float headY, float horizontalAngle) {
        instance.setIdentityTransform()
                .translate(getVisualPosition())
                .translateY(headY)
                .translate(0.5F, 0.0F, 0.5F)
                .rotateY(horizontalAngle)
                .translate(-0.5F, 0.0F, -0.5F)
                .setChanged();
    }

    private boolean isBound() {
        if (blockEntity instanceof BlazeBurnerFreightAccess access
                && access.createAeroFreight$isManifestKeeper()) {
            return true;
        }
        return BlazeBurnerFreightClientState.isBound(blockEntity);
    }

    @Override
    protected void _delete() {
        nativeVisual.delete();
        if (blueHeadset != null) {
            blueHeadset.delete();
        }
        if (blackHeadset != null) {
            blackHeadset.delete();
        }
    }
}
