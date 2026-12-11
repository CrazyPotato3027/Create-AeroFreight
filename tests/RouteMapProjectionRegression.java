// SPDX-License-Identifier: MPL-2.0

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/** Check the geometric adapter independently of either optional map mod. */
public final class RouteMapProjectionRegression {
    public static void main(String[] args) throws Exception {
        Class<?> type = Class.forName("cn.blockforge.generated.createareofreight.client.RouteMapProjection");
        Constructor<?> make = type.getDeclaredConstructor(double.class, double.class, double.class,
                double.class, double.class, double.class);
        make.setAccessible(true);
        Method sx = method(type, "screenX", double.class, double.class, double.class);
        Method sy = method(type, "screenY", double.class, double.class, double.class);
        Method wx = method(type, "worldX", double.class, double.class, double.class);
        Method wz = method(type, "worldZ", double.class, double.class, double.class);
        Method valid = method(type, "valid");
        for (int turns = 0; turns < 4; turns++) {
            double angle = Math.PI * turns / 2 + Math.PI / 4;
            double c = Math.cos(angle), s = Math.sin(angle);
            Object projection = make.newInstance(c, -s, 0, .5 * s, .5 * c, -.866);
            if (!(boolean) valid.invoke(projection)) throw new AssertionError("Valid view rejected");
            for (double x : new double[]{-100000, -2.5, 0, 4000})
                for (double z : new double[]{-720, 0, 50000})
                    for (double y : new double[]{-64, 0, 320}) {
                        double px = (double) sx.invoke(projection, x, y, z);
                        double py = (double) sy.invoke(projection, x, y, z);
                        near(x, (double) wx.invoke(projection, px, py, y));
                        near(z, (double) wz.invoke(projection, px, py, y));
                    }
        }
        Object singular = make.newInstance(1d, 1d, 0d, 1d, 1d, 0d);
        if ((boolean) valid.invoke(singular)) throw new AssertionError("Singular projection allowed");
        System.out.println("Route map projection regression passed.");
    }
    private static Method method(Class<?> type, String name, Class<?>... args) throws Exception {
        Method m = type.getDeclaredMethod(name, args);
        m.setAccessible(true);
        return m;
    }
    private static void near(double expected, double actual) {
        if (Math.abs(expected - actual) > 1e-6) throw new AssertionError(expected + " != " + actual);
    }
}
