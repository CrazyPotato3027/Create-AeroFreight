// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import cn.blockforge.generated.createareofreight.WaypointSyncPayload;
import cn.blockforge.generated.createareofreight.client.ui.OrderTypeDisplay;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Xaero 可选联动适配器：只响应货运清单明确发起的单订单增删请求。 */
public final class XaeroWaypointBridge {
    private static final String PREFIX = "generated_mod_";
    private static final String ORDER_PREFIX = PREFIX + "order_";
    private static final String XAERO_SESSION = "xaero.common.XaeroMinimapSession";

    private XaeroWaypointBridge() {
    }

    public static boolean apply(WaypointSyncPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return false;
        String action = payload.destinations().getString("Action");
        if (!action.equals("add") && !action.equals("remove")) return false;
        String orderId = payload.destinations().getString("OrderId");
        if (orderId.isEmpty()) return false;

        try {
            // Prefer Xaero's own persistence; avoid rewriting its file after a successful save.
            if (applyToLoadedXaero(payload, action, orderId)) return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Xaero 尚未完成客户端会话初始化时，继续尝试直接更新当前世界文件。
        }
        return applyToXaeroWorldFile(minecraft, payload, action, orderId);
    }

    private static boolean applyToLoadedXaero(WaypointSyncPayload payload, String action, String orderId)
            throws ReflectiveOperationException {
        Class<?> sessionType = Class.forName(XAERO_SESSION);
        Object session = sessionType.getMethod("getCurrentSession").invoke(null);
        if (session == null) return false;

        Object manager = invoke(session, "getWaypointsManager");
        Object world = invoke(manager, "getCurrentWorld");
        if (world == null) return false;
        Object set = invoke(world, "getCurrentSet");
        if (set == null) return false;
        @SuppressWarnings("unchecked")
        List<Object> waypoints = (List<Object>) invoke(set, "getList");

        removeOrderWaypoint(waypoints, orderId);
        if (action.equals("add")) {
            String freightType = freightType(payload);
            String name = waypointName(orderId, freightType);
            Class<?> waypointType = Class.forName("xaero.common.minimap.waypoints.Waypoint");
            Constructor<?> constructor = waypointType.getConstructor(
                    int.class, int.class, int.class, String.class, String.class,
                    int.class, int.class, boolean.class);
            waypoints.add(constructor.newInstance(
                    payload.destinations().getInt("X"), payload.destinations().getInt("Y"),
                    payload.destinations().getInt("Z"), name, freightType, 6, 0, false));
        }

        Object worldManagerIo = worldManagerIo(session, manager);
        invoke(worldManagerIo, "saveWorld", new Class<?>[]{world.getClass().getSuperclass()}, world);
        try {
            refreshLoadedXaero(session);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Rendering refresh is optional once Xaero has saved its live waypoint collection.
        }
        return true;
    }

    private static void removeOrderWaypoint(List<Object> waypoints, String orderId) throws ReflectiveOperationException {
        Iterator<Object> iterator = waypoints.iterator();
        while (iterator.hasNext()) {
            Object waypoint = iterator.next();
            Object value = invoke(waypoint, "getName");
            if (value instanceof String name && isOrderWaypointName(name, orderId)) {
                iterator.remove();
            }
        }
    }

    private static void refreshLoadedXaero(Object session) throws ReflectiveOperationException {
        Object modMain = invoke(session, "getModMain");
        Object minimap = invoke(modMain, "getMinimap");
        if (minimap == null) return;
        Object renderer = invoke(minimap, "getWaypointMapRenderer");
        if (renderer != null) invoke(renderer, "updateWaypointCollection");
    }

    private static Object worldManagerIo(Object session, Object manager) throws ReflectiveOperationException {
        try {
            return invoke(manager, "getWorldManagerIO");
        } catch (NoSuchMethodException olderVersion) {
            return invoke(session, "getWorldManagerIO");
        }
    }

    private static boolean applyToXaeroWorldFile(Minecraft minecraft, WaypointSyncPayload payload,
                                               String action, String orderId) {
        try {
            Class<?> sessionType = Class.forName(XAERO_SESSION);
            Object session = sessionType.getMethod("getCurrentSession").invoke(null);
            if (session == null) return false;
            Object manager = invoke(session, "getWaypointsManager");
            Object world = invoke(manager, "getCurrentWorld");
            if (world == null) return false;
            Object worldManagerIo = worldManagerIo(session, manager);
            Object fileObject = invoke(worldManagerIo, "getWorldFile",
                    new Class<?>[]{world.getClass().getSuperclass()}, world);
            if (!(fileObject instanceof Path file)) return false;

            List<String> lines = Files.exists(file)
                    ? new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8)) : new ArrayList<>();
            lines.removeIf(line -> isOrderWaypointLine(line, orderId));
            if (action.equals("add")) {
                Object set = invoke(world, "getCurrentSet");
                String setName = set == null ? "Internal" : String.valueOf(invoke(set, "getName"));
                String freightType = freightType(payload);
                lines.add("waypoint:" + waypointName(orderId, freightType) + ":" + freightType
                        + ":" + payload.destinations().getInt("X") + ":" + payload.destinations().getInt("Y") + ":"
                        + payload.destinations().getInt("Z") + ":6:false:0:" + setName + ":false:0:0:0:false");
            }
            if (lines.isEmpty()) {
                Files.deleteIfExists(file);
            } else {
                Files.createDirectories(file.getParent());
                Files.write(file, lines, StandardCharsets.UTF_8);
            }
            return true;
        } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // 路径点是可选联动，文件不可写时不影响订单功能。
            return false;
        }
    }

    private static boolean isOrderWaypointLine(String line, String orderId) {
        if (!line.startsWith("waypoint:")) return false;
        String[] fields = line.split(":", -1);
        return fields.length > 1 && isOrderWaypointName(fields[1], orderId);
    }

    private static boolean isOrderWaypointName(String name, String orderId) {
        String legacyPrefix = ORDER_PREFIX + orderId;
        return name.equals("普通" + orderId) || name.equals("快递" + orderId)
                || name.equals("Normal" + orderId) || name.equals("Express" + orderId)
                || name.equals("长途" + orderId) || name.equals("专线" + orderId)
                || name.equals(legacyPrefix) || name.startsWith(legacyPrefix + "_");
    }

    private static String freightType(WaypointSyncPayload payload) {
        String type = payload.destinations().getString("Type");
        return OrderTypeDisplay.text("快递".equals(type) || "express".equalsIgnoreCase(type) ? "快递" : "普通");
    }

    private static String waypointName(String orderId, String freightType) {
        return cleanName(freightType) + orderId;
    }

    private static Object invoke(Object target, String method, Class<?>[] parameterTypes, Object... args)
            throws ReflectiveOperationException {
        Method reflected = target.getClass().getMethod(method, parameterTypes);
        return reflected.invoke(target, args);
    }

    private static Object invoke(Object target, String method) throws ReflectiveOperationException {
        return invoke(target, method, new Class<?>[0]);
    }

    private static String cleanName(String value) {
        String cleaned = value == null ? "" : value.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return cleaned.isEmpty() ? "waypoint" : cleaned;
    }
}
