// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** 缓存 Create 烈焰人渲染私有成员，避免每帧重复查找反射元数据。 */
public final class BlazeBurnerRenderReflection {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Access access;
    private static volatile boolean resolutionFailed;
    private static volatile boolean invocationWarningLogged;

    private BlazeBurnerRenderReflection() {}

    public static float readLerped(BlockEntity blockEntity, String fieldName, float partialTick) {
        Access resolved = resolve(blockEntity.getClass());
        if (resolved == null) return 0.0F;
        try {
            Field field = "headAnimation".equals(fieldName) ? resolved.headAnimation() : resolved.headAngle();
            Object value = field.get(blockEntity);
            return ((Number) resolved.lerpedValue().invoke(value, partialTick)).floatValue();
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logInvocationFailure(exception);
            return 0.0F;
        }
    }

    public static boolean renderNativeFading(BlockEntity blockEntity, PoseStack poseStack,
                                             MultiBufferSource bufferSource, float bob, float angle) {
        Access resolved = resolve(blockEntity.getClass());
        if (resolved == null) return false;
        try {
            resolved.renderShared().invoke(null, poseStack, null, bufferSource, blockEntity.getLevel(),
                    blockEntity.getBlockState(), resolved.fading(), bob, angle, false, false, null,
                    blockEntity.hashCode());
            return true;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logInvocationFailure(exception);
            return false;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Access resolve(Class<?> blockEntityClass) {
        Access current = access;
        if (current != null || resolutionFailed) return current;
        synchronized (BlazeBurnerRenderReflection.class) {
            if (access != null || resolutionFailed) return access;
            try {
                Field headAnimation = findField(blockEntityClass, "headAnimation");
                Field headAngle = findField(blockEntityClass, "headAngle");
                Method lerpedValue = headAnimation.getType().getMethod("getValue", float.class);
                Class<?> rendererClass = Class.forName(
                        "com.simibubi.create.content.processing.burner.BlazeBurnerRenderer");
                Class<?> heatLevelClass = Class.forName(
                        "com.simibubi.create.content.processing.burner.BlazeBurnerBlock$HeatLevel");
                Object fading = Enum.valueOf((Class) heatLevelClass, "FADING");
                Method renderShared = null;
                for (Method candidate : rendererClass.getMethods()) {
                    if (candidate.getName().equals("renderShared") && candidate.getParameterCount() == 12) {
                        renderShared = candidate;
                        break;
                    }
                }
                if (renderShared == null) throw new NoSuchMethodException("BlazeBurnerRenderer.renderShared/12");
                access = new Access(headAnimation, headAngle, lerpedValue, renderShared, fading);
                return access;
            } catch (ReflectiveOperationException | RuntimeException exception) {
                resolutionFailed = true;
                LOGGER.warn("无法解析 Create 烈焰人渲染接口，货运耳机将使用安全降级路径", exception);
                return null;
            }
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static void logInvocationFailure(Exception exception) {
        if (invocationWarningLogged) return;
        invocationWarningLogged = true;
        LOGGER.warn("调用 Create 烈焰人渲染接口失败，后续帧不再重复记录", exception);
    }

    private record Access(Field headAnimation, Field headAngle, Method lerpedValue,
                          Method renderShared, Object fading) {}
}
