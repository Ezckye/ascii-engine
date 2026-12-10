package aop.render;

import java.util.ArrayList;
import java.util.List;

/**
 * Shapes plus one star light (directional, or a point at the star itself): hard shadows, specular highlights,
 * atmosphere rims, night-side lights, pulsing glows, point-light particles, and an optional nebula backdrop.
 */
public final class Scene {
    private static final Vec3 CITY_LIGHT = new Vec3(1.0, 0.72, 0.38);

    private final List<Shape> shapes = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private Vec3 toLight = new Vec3(-1, 1, -1).normalize();
    private Vec3 lightPos; // non-null: light comes from this point
    private Vec3 lightColor = new Vec3(1, 1, 1);
    private double ambient = 0.05;
    private double time;
    private Vec3 nebulaTint;
    private long nebulaSeed;
    private boolean nebulaOn = true;
    private double particleRef = 20;
    private boolean sky = true;

    public Scene add(Shape s) { shapes.add(s); return this; }
    public Scene add(Particle p) { particles.add(p); return this; }
    public List<Particle> particles() { return particles; }

    public void setLight(Vec3 towardLight, Vec3 color) {
        this.toLight = towardLight.normalize();
        this.lightPos = null;
        this.lightColor = color;
    }

    /** Light from a point (the system's star), so every planet is lit from the centre. */
    public void setPointLight(Vec3 at, Vec3 color) {
        this.lightPos = at;
        this.lightColor = color;
    }

    public void setAmbient(double ambient) { this.ambient = ambient; }
    public void setTime(double seconds) { this.time = seconds; }
    public double time() { return time; }

    /** Distance at which particles show at their stated gain; nearer ones are brighter. */
    public void setParticleRef(double d) { this.particleRef = d; }
    public double particleRef() { return particleRef; }

    private Vec3[] placed;          // where every particle is at placedTime
    private double placedTime = Double.NaN;
    private int placedCount = -1;

    /**
     * Where every particle is at the scene's time, in the order of {@link #particles()}. Worked out once per
     * moment, on all cores, and kept: the main view and the console preview draw the same instant, and the
     * galaxy alone has some sixteen thousand stars to turn round the core.
     */
    public synchronized Vec3[] particlePositions() {
        int n = particles.size();
        if (placed == null || placedTime != time || placedCount != n) {
            Vec3[] out = new Vec3[n];
            double at = time;
            java.util.stream.IntStream.range(0, n).parallel().forEach(i -> out[i] = particles.get(i).at(at));
            placed = out;
            placedTime = time;
            placedCount = n;
        }
        return placed;
    }
    public void showSky(boolean on) { this.sky = on; }
    public boolean sky() { return sky; }

    /** A faint coloured cloud behind everything, varying with view direction. */
    public void setNebula(Vec3 tint, long seed) { this.nebulaTint = tint; this.nebulaSeed = seed; }
    public void showNebula(boolean on) { this.nebulaOn = on; }
    public boolean hasNebula() { return nebulaTint != null; }

    Hit trace(Ray ray, double tMin, double tMax) {
        Hit best = null;
        double closest = tMax;
        for (Shape s : shapes) {
            Hit h = s.intersect(ray, tMin, closest);
            if (h != null) { best = h; closest = h.t(); }
        }
        return best;
    }

    private boolean occluded(Vec3 from, Vec3 dir, double maxT) {
        Ray toStar = new Ray(from, dir);
        for (Shape s : shapes) if (s.occludes(toStar, 1e-4, maxT)) return true;
        return false;
    }

    /** Backdrop colour for a ray that hit nothing (black without a nebula). Drifts slowly with time. */
    Vec3 background(Vec3 dir) {
        if (nebulaTint == null || !nebulaOn) return Vec3.ZERO;
        Vec3 d = new Vec3(dir.x() + time * 0.004, dir.y(), dir.z() - time * 0.003);
        // Broad curling shapes from nested sines (no lattice, so no straight edges), with fractal noise for texture.
        double s = (nebulaSeed % 97) * 0.37;
        double plasma = Math.sin(d.x() * 3.1 + s + 1.7 * Math.sin(d.y() * 2.3 + s * 2))
                + Math.sin(d.y() * 3.7 - s + 1.5 * Math.sin(d.z() * 2.9))
                + Math.sin(d.z() * 3.3 + 1.9 * Math.sin(d.x() * 2.1 - s));
        double n = 0.5 + 0.06 * plasma + 0.3 * Noise.cloud(d.mul(2.4), nebulaSeed, 4);
        double wisps = Math.max(0, n - 0.5) * 3.2;
        double hue = 0.5 + 0.5 * Math.sin(d.x() * 2.1 + d.z() * 1.7 + s);
        Vec3 alt = new Vec3(nebulaTint.z(), nebulaTint.x(), nebulaTint.y()); // a second hue for variety
        Vec3 c = nebulaTint.mul(1 - hue).add(alt.mul(hue));
        return c.mul(wisps * wisps * 0.9);
    }

    Vec3 shade(Ray ray) { return shade(ray, null); }

    /**
     * Colour seen along the ray (channels 0 to 1, unclamped), or null for empty space.
     * If depth is given, depth[0] receives the hit distance.
     */
    Vec3 shade(Ray ray, double[] depth) {
        Hit h = trace(ray, 1e-4, Double.MAX_VALUE);
        if (h == null) return null;
        if (depth != null) depth[0] = h.t();
        Material m = h.material();
        Vec3 n = h.normal();
        Vec3 view = ray.dir().mul(-1);
        Vec3 l = toLight;
        double lightDist = Double.MAX_VALUE;
        if (lightPos != null) {
            Vec3 d = lightPos.sub(h.point());
            lightDist = d.length();
            l = lightDist > 0 ? d.mul(1 / lightDist) : toLight;
        }
        double facing = n.dot(l);
        double lambert = Math.max(0, facing);
        boolean lightable = m.emissive() < 0.7; // suns are not worth a shadow ray
        if (lightable && lambert > 0 && occluded(h.point().add(n.mul(1e-3)), l, lightDist)) lambert = 0;

        double spec = 0;
        if (lambert > 0 && m.specular() > 0) {
            Vec3 half = l.add(view).normalize();
            spec = m.specular() * Math.pow(Math.max(0, n.dot(half)), m.glossiness());
        }
        // Atmosphere: glow where the surface turns away from the viewer, only on the day side.
        double rim = 0;
        if (m.rim() > 0) {
            double edge = 1 - Math.max(0, n.dot(view));
            double day = Math.max(0, facing + 0.25);
            rim = m.rim() * Math.pow(edge, 3) * Math.min(1, day * 1.5);
        }
        double emissive = m.emissive() * h.albedo();
        if (m.pulse()) emissive *= 0.8 + 0.2 * Math.sin(time * 2.4 + h.point().x() * 0.7);

        Vec3 base = h.tint().mul(h.albedo());
        Vec3 color = base.mul(ambient)
                .add(mulEach(base, lightColor).mul(lambert * 1.3))
                .add(lightColor.mul(spec))
                .add(h.tint().mul(emissive))
                .add(m.tint().mul(rim));
        // Night side: lights where the surface pattern is bright (land, foundries), fading in past the terminator.
        if (m.night() > 0 && facing < 0.05 && h.albedo() > 0.7 && h.albedo() < 0.95) {
            double dark = Math.min(1, (0.05 - facing) * 4);
            color = color.add(CITY_LIGHT.mul(m.night() * dark * (h.albedo() - 0.7) * 3.5));
        }
        return color;
    }

    private static Vec3 mulEach(Vec3 a, Vec3 b) { return new Vec3(a.x() * b.x(), a.y() * b.y(), a.z() * b.z()); }
}
