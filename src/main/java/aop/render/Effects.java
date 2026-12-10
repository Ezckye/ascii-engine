package aop.render;

import java.util.List;

/** Character-grid effects drawn over a rendered {@link Frame}: orbit paths, warp streaks, and a decode shimmer. */
public final class Effects {
    private Effects() {}

    /** Draws each closed path with line characters that follow its slope, in cells that are still empty. */
    public static void orbits(Frame f, Camera cam, List<Vec3[]> paths, double cellAspect, int rgb) {
        for (Vec3[] path : paths) {
            double[] prev = cam.project(path[path.length - 1], f.cols(), f.rows());
            for (Vec3 p : path) {
                double[] at = cam.project(p, f.cols(), f.rows());
                if (at != null && prev != null) line(f, prev, at, cellAspect, rgb);
                prev = at;
            }
        }
    }

    private static void line(Frame f, double[] a, double[] b, double cellAspect, int rgb) {
        double dx = b[0] - a[0], dy = b[1] - a[1];
        int steps = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)));
        if (steps > f.cols()) return; // a segment that wraps behind the camera
        char ch = slope(dx * cellAspect, dy);
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0 : i / (double) steps;
            int c = (int) Math.floor(a[0] + dx * t), r = (int) Math.floor(a[1] + dy * t);
            if (c >= 0 && r >= 0 && c < f.cols() && r < f.rows() && f.open(c, r)) f.set(c, r, ch, rgb);
        }
    }

    /** The line character nearest to a direction given in square units (y down). */
    static char slope(double dx, double dy) {
        double a = Math.toDegrees(Math.atan2(-dy, dx));
        a = ((a % 180) + 180) % 180;
        return a < 22.5 || a >= 157.5 ? '-' : a < 67.5 ? '/' : a < 112.5 ? '|' : '\\';
    }

    /** Stars streaking out from the centre during a jump. strength 0 to 1. */
    public static void warp(Frame f, double strength, double time, double cellAspect) {
        if (strength <= 0.02) return;
        int cols = f.cols(), rows = f.rows();
        double cx = cols / 2.0, cy = rows / 2.0, maxR = Math.hypot(cx * cellAspect, cy);
        int streaks = 70 + (cols * rows) / 500;
        for (int i = 0; i < streaks; i++) {
            double h = hash(i, 17, 1), h2 = hash(i, 29, 2);
            double ang = h * Math.PI * 2;
            double pos = (h2 + time * (0.9 + h)) % 1.0;
            double r0 = (0.06 + pos * pos) * maxR, len = strength * (2 + r0 * 0.45);
            double ux = Math.cos(ang) / cellAspect, uy = -Math.sin(ang);
            char ch = slope(Math.cos(ang), -Math.sin(ang));
            int v = (int) (110 + 145 * strength * Math.min(1, pos * 2));
            int rgb = (int) (v * 0.8) << 16 | (int) (v * 0.9) << 8 | v;
            for (double d = 0; d < len; d += 0.5) {
                int c = (int) (cx + ux * (r0 + d)), r = (int) (cy + uy * (r0 + d));
                if (c >= 0 && r >= 0 && c < cols && r < rows && f.open(c, r)) f.set(c, r, ch, rgb);
            }
        }
    }

    /** Scrambles a share of the drawn characters, as if the picture were still being decoded. amount 0 to 1. */
    public static void decode(Frame f, double amount, long seed) {
        if (amount <= 0) return;
        String ramp = AsciiRenderer.RAMP;
        for (int r = 0; r < f.rows(); r++) {
            for (int c = 0; c < f.cols(); c++) {
                if (f.charAt(c, r) == ' ') continue;
                double h = hash(c, r, seed);
                if (h < amount) f.set(c, r, ramp.charAt(1 + (int) (hash(r, c, seed + 3) * (ramp.length() - 1))), f.colorAt(c, r));
            }
        }
    }

    static double hash(int a, int b, long seed) {
        long h = seed * 0x9E3779B97F4A7C15L ^ (a * 0xC2B2AE3D27D4EB4FL) ^ (b * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }
}
