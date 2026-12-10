package aop.render;

/**
 * Surface response for shading.
 *
 * @param tint       base colour, each channel 0 to 1 (multiplies the surface pattern)
 * @param specular   strength of the Blinn-Phong highlight, 0 to 1
 * @param glossiness Blinn-Phong exponent; higher means a tighter highlight
 * @param emissive   light the surface gives off by itself (suns, live Gates)
 * @param rim        atmosphere glow at the lit limb, 0 to 1
 * @param night      city or foundry lights on the night side, 0 to 1
 * @param pulse      whether the emissive glow pulses over time (live Gates)
 */
public record Material(Vec3 tint, double specular, double glossiness, double emissive, double rim,
                       double night, boolean pulse) {
    public static Material matte(Vec3 tint) { return new Material(tint, 0, 1, 0, 0, 0, false); }
    public static Material ocean(Vec3 tint) { return new Material(tint, 0.55, 60, 0, 0.45, 0, false); }
    public static Material metal(Vec3 tint) { return new Material(tint, 0.8, 120, 0, 0, 0, false); }
    public static Material glow(Vec3 tint, double strength) { return new Material(tint, 0, 1, strength, 0, 0, false); }

    public Material withNight(double lights) { return new Material(tint, specular, glossiness, emissive, rim, lights, pulse); }
    public Material pulsing() { return new Material(tint, specular, glossiness, emissive, rim, night, true); }
}
