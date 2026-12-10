package com.aurora.launcher;

/** Original quintic corner. The endpoints have zero normal acceleration and
 * join the straight edges with continuous tangent and curvature. */
final class CornerCurve {
    private CornerCurve() {}

    static double x(double t) { return 1.0 - y(1.0 - t); }
    static double y(double t) {
        double u = 1.0 - t;
        return 1.8 * u * u * t * t * t + 2.75 * u * t * t * t * t + t * t * t * t * t;
    }
    static double dx(double t) { return dy(1.0 - t); }
    static double dy(double t) {
        double u = 1.0 - t;
        return 5.0 * (.18 * 6 * u * u * t * t + .37 * 4 * u * t * t * t + .45 * t * t * t * t);
    }
}
