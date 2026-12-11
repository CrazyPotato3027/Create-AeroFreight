// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

/** Screen-space basis per requested zoom, measured from the provider's own projection. */
record RouteMapProjection(double xx, double xz, double xy, double yx, double yz, double yy) {
    static final RouteMapProjection FLAT = new RouteMapProjection(1, 0, 0, 0, 1, 0);

    boolean valid() {
        double det = xx * yz - xz * yx;
        return Double.isFinite(xx) && Double.isFinite(xz) && Double.isFinite(xy)
                && Double.isFinite(yx) && Double.isFinite(yz) && Double.isFinite(yy)
                && Double.isFinite(det) && Math.abs(det) > 1.e-6;
    }
    double screenX(double x, double y, double z) { return xx * x + xy * y + xz * z; }
    double screenY(double x, double y, double z) { return yx * x + yy * y + yz * z; }
    double worldX(double screenX, double screenY, double y) {
        double x = screenX - xy * y, z = screenY - yy * y;
        return (yz * x - xz * z) / (xx * yz - xz * yx);
    }
    double worldZ(double screenX, double screenY, double y) {
        double x = screenX - xy * y, z = screenY - yy * y;
        return (xx * z - yx * x) / (xx * yz - xz * yx);
    }
}
