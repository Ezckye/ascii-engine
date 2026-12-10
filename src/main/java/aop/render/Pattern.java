package aop.render;

/**
 * Surface patterns for bodies. Each takes a per-body seed so two rocky moons never look the same,
 * and most vary the colour as well as the brightness (land against sea, storm tops, dust in maria).
 */
public enum Pattern {
    /** Gas giant: latitude bands warped by turbulence, with pale and dark belts and storm ovals. */
    BANDED {
        Surface surface(long seed) {
            return new Surface() {
                public double albedo(Vec3 p) {
                    double warp = Noise.fbm(p.mul(2.5), seed, 4) - 0.5;
                    double fine = Noise.fbm(new Vec3(p.x() * 3, p.y() * 26, p.z() * 3), seed + 5, 3) - 0.5;
                    double bands = Math.sin(p.y() * 18 + warp * 6) * 0.26 + Math.sin(p.y() * 43 + warp * 9) * 0.08;
                    double oval = Noise.value(new Vec3(p.x() * 5, p.y() * 9, p.z() * 5), seed + 9);
                    return clamp(0.56 + bands + fine * 0.22 + (oval > 0.8 ? (oval - 0.8) * 1.6 : 0));
                }
                public Vec3 tint(Vec3 p, double a, Vec3 base) {
                    // Bright zones go pale, dark belts go rusty.
                    return mix(new Vec3(base.x() * 0.95, base.y() * 0.72, base.z() * 0.6), mix(base, WHITE, 0.35), smooth(a, 0.35, 0.8));
                }
            };
        }
    },
    /** Storm ocean world: banded cloud decks, turbulence, and great storms with bright tops. */
    STORM_OCEAN {
        Surface surface(long seed) {
            return new Surface() {
                public double albedo(Vec3 p) {
                    double lat = Math.asin(Math.max(-1, Math.min(1, p.y())));
                    double lon = Math.atan2(p.z(), p.x());
                    double bands = Math.sin(lat * 14 + 0.9 * Math.sin(lon * 3 + lat * 4));
                    double clouds = Noise.fbm(p.mul(4), seed, 5);
                    double swirl = Noise.fbm(p.mul(9).add(new Vec3(clouds * 2, 0, clouds * 2)), seed + 3, 3) - 0.5;
                    double storm = Math.exp(-(sq(lat - 0.35) + sq(lon - 1.1)) * 25)
                            + 0.7 * Math.exp(-(sq(lat + 0.5) + sq(lon + 1.9)) * 40)
                            + 0.5 * Math.exp(-(sq(lat + 0.1) + sq(lon - 2.6)) * 60);
                    return clamp(0.5 + 0.17 * bands + 0.36 * clouds + 0.22 * swirl + 0.38 * storm);
                }
                public Vec3 tint(Vec3 p, double a, Vec3 base) {
                    // Deep water is darker and bluer; cloud tops are near white.
                    return mix(new Vec3(base.x() * 0.8, base.y() * 0.95, base.z() * 1.1), WHITE, smooth(a, 0.6, 1.0) * 0.8);
                }
            };
        }
    },
    /** Airless rock: maria, highlands, crater rims and ray systems from fractal noise. */
    ROCKY {
        Surface surface(long seed) {
            return new Surface() {
                public double albedo(Vec3 p) {
                    double n = Noise.fbm(p.mul(3), seed, 6);
                    double maria = n < 0.45 ? 0.6 : 1.0;
                    double pits = Noise.value(p.mul(11), seed + 21);
                    double rim = Math.abs(pits - 0.72) < 0.035 ? 0.22 : pits > 0.755 ? -0.16 : 0; // bright rim, dark floor
                    double rough = Noise.fbm(p.mul(24), seed + 4, 2) - 0.5;
                    return clamp((0.4 + 0.6 * n) * maria + rim + rough * 0.12);
                }
                public Vec3 tint(Vec3 p, double a, Vec3 base) {
                    return mix(new Vec3(base.x() * 0.8, base.y() * 0.78, base.z() * 0.85), base, smooth(a, 0.3, 0.6));
                }
            };
        }
    },
    /** Ice: bright plains, two scales of dark fractures, and bluish hollows. */
    ICE {
        Surface surface(long seed) {
            return new Surface() {
                public double albedo(Vec3 p) {
                    double n = Noise.fbm(p.mul(6), seed, 4);
                    double fine = Noise.fbm(p.mul(15), seed + 2, 3);
                    double plains = 0.52 + 0.3 * Noise.fbm(p.mul(2.5), seed + 8, 4);
                    if (Math.abs(n - 0.5) < 0.018) return 0.25;
                    if (Math.abs(fine - 0.5) < 0.012) return 0.4;
                    return plains;
                }
                public Vec3 tint(Vec3 p, double a, Vec3 base) {
                    return a < 0.45 ? new Vec3(base.x() * 0.75, base.y() * 0.6, base.z() * 0.55) // rust-stained cracks
                            : mix(new Vec3(base.x() * 0.8, base.y() * 0.92, base.z()), WHITE, smooth(a, 0.62, 0.8));
                }
            };
        }
    },
    /**
     * Archipelago world. Albedo bands: sea 0.28 to 0.46 (deep to shelf), land 0.72 to 0.9 (shore to peak),
     * polar ice 0.96, cloud 1.0. The bands also tell the shader where night lights belong (land).
     */
    TERRAN {
        Surface surface(long seed) {
            return new Surface() {
                public double albedo(Vec3 p) {
                    double cloud = Noise.fbm(p.mul(5).add(new Vec3(0, p.y() * 3, 0)), seed + 99, 4);
                    if (cloud > 0.63) return 1.0;
                    double land = Noise.fbm(p.mul(2.2), seed, 6);
                    double ice = Math.abs(p.y()) + 0.08 * (Noise.value(p.mul(7), seed + 17) - 0.5);
                    if (ice > 0.9) return 0.96;
                    if (land > 0.56) return Math.min(0.9, 0.72 + (land - 0.56) * 2.2);
                    return 0.28 + Math.max(0, land - 0.3) * 0.7;
                }
                public Vec3 tint(Vec3 p, double a, Vec3 base) {
                    if (a >= 0.95) return WHITE;
                    if (a < 0.6) return mix(new Vec3(0.2, 0.42, 0.95), new Vec3(0.3, 0.8, 0.85), smooth(a, 0.3, 0.46));
                    return mix(new Vec3(0.5, 0.85, 0.42), new Vec3(0.85, 0.74, 0.55), smooth(a, 0.74, 0.9));
                }
            };
        }
    },
    FLAT {
        Surface surface(long seed) {
            // Hull plating: panel lines in latitude and longitude.
            return p -> {
                double lon = Math.atan2(p.z(), p.x());
                boolean seam = Math.abs(Math.sin(p.y() * 9)) < 0.1 || Math.abs(Math.sin(lon * 6)) < 0.08;
                return seam ? 0.55 : 0.9;
            };
        }
    };

    private static final Vec3 WHITE = new Vec3(1, 1, 1);

    abstract Surface surface(long seed);

    private static double sq(double v) { return v * v; }
    private static double clamp(double v) { return Math.max(0.05, Math.min(1, v)); }
    private static double smooth(double v, double lo, double hi) {
        double t = Math.max(0, Math.min(1, (v - lo) / (hi - lo)));
        return t * t * (3 - 2 * t);
    }
    private static Vec3 mix(Vec3 a, Vec3 b, double t) { return a.add(b.sub(a).mul(t)); }
}
