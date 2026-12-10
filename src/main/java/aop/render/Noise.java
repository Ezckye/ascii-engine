package aop.render;

/** Deterministic 3D value noise and fractal sum, seeded per body so planets differ but never flicker. */
public final class Noise {
    private Noise() {}

    private static double lattice(int x, int y, int z, long seed) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53; // 0..1
    }

    private static double smooth(double t) { return t * t * (3 - 2 * t); }

    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    /** Value noise in 0..1. */
    public static double value(Vec3 p, long seed) {
        int x0 = (int) Math.floor(p.x()), y0 = (int) Math.floor(p.y()), z0 = (int) Math.floor(p.z());
        double fx = smooth(p.x() - x0), fy = smooth(p.y() - y0), fz = smooth(p.z() - z0);
        double c000 = lattice(x0, y0, z0, seed), c100 = lattice(x0 + 1, y0, z0, seed);
        double c010 = lattice(x0, y0 + 1, z0, seed), c110 = lattice(x0 + 1, y0 + 1, z0, seed);
        double c001 = lattice(x0, y0, z0 + 1, seed), c101 = lattice(x0 + 1, y0, z0 + 1, seed);
        double c011 = lattice(x0, y0 + 1, z0 + 1, seed), c111 = lattice(x0 + 1, y0 + 1, z0 + 1, seed);
        double x00 = lerp(c000, c100, fx), x10 = lerp(c010, c110, fx);
        double x01 = lerp(c001, c101, fx), x11 = lerp(c011, c111, fx);
        return lerp(lerp(x00, x10, fy), lerp(x01, x11, fy), fz);
    }

    private static double grad(int x, int y, int z, long seed, double dx, double dy, double dz) {
        // One of twelve edge directions, chosen by hash.
        int h = (int) (lattice(x, y, z, seed) * 12);
        double u = h < 8 ? dx : dy, v = h < 4 ? dy : h == 9 || h == 11 ? dx : dz;
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }

    /** Gradient (Perlin) noise, about -1..1. Smoother than value noise, with no lattice-aligned blocks. */
    public static double gradient(Vec3 p, long seed) {
        int x0 = (int) Math.floor(p.x()), y0 = (int) Math.floor(p.y()), z0 = (int) Math.floor(p.z());
        double dx = p.x() - x0, dy = p.y() - y0, dz = p.z() - z0;
        double fx = dx * dx * dx * (dx * (dx * 6 - 15) + 10), fy = dy * dy * dy * (dy * (dy * 6 - 15) + 10),
                fz = dz * dz * dz * (dz * (dz * 6 - 15) + 10);
        double x00 = lerp(grad(x0, y0, z0, seed, dx, dy, dz), grad(x0 + 1, y0, z0, seed, dx - 1, dy, dz), fx);
        double x10 = lerp(grad(x0, y0 + 1, z0, seed, dx, dy - 1, dz), grad(x0 + 1, y0 + 1, z0, seed, dx - 1, dy - 1, dz), fx);
        double x01 = lerp(grad(x0, y0, z0 + 1, seed, dx, dy, dz - 1), grad(x0 + 1, y0, z0 + 1, seed, dx - 1, dy, dz - 1), fx);
        double x11 = lerp(grad(x0, y0 + 1, z0 + 1, seed, dx, dy - 1, dz - 1), grad(x0 + 1, y0 + 1, z0 + 1, seed, dx - 1, dy - 1, dz - 1), fx);
        return lerp(lerp(x00, x10, fy), lerp(x01, x11, fy), fz);
    }

    /** Fractal sum of gradient noise, about -1..1. */
    public static double cloud(Vec3 p, long seed, int octaves) {
        double sum = 0, amp = 0.5, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * gradient(p, seed + i);
            norm += amp;
            amp *= 0.5;
            p = new Vec3(p.y() * 2.03 + 1.7, p.z() * 2.03 - 3.1, p.x() * 2.03 + 0.6); // swap axes each octave
        }
        return sum / norm;
    }

    /** Fractal sum of value noise, 0..1. */
    public static double fbm(Vec3 p, long seed, int octaves) {
        double sum = 0, amp = 0.5, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * value(p, seed + i);
            norm += amp;
            amp *= 0.5;
            p = p.mul(2.03);
        }
        return sum / norm;
    }
}
