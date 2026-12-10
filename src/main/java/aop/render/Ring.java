package aop.render;

/**
 * A flat annulus: a planetary ring, a Gate, or a station's habitat ring. Two-sided.
 * The surface is asked for (radial 0..1, angle in radians, 0), so patterns can vary around the ring.
 */
public final class Ring implements Shape {
    private Vec3 center;
    private final Vec3 normal, axisU, axisV;
    private final double inner;
    private final double outer;
    private final Surface surface;
    private final Material material;
    private boolean castsShadow = true;

    public Ring(Vec3 center, Vec3 normal, double inner, double outer, Surface surface, Material material) {
        this.center = center;
        this.normal = normal.normalize();
        Vec3 ref = Math.abs(this.normal.y()) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        this.axisU = ref.cross(this.normal).normalize();
        this.axisV = this.normal.cross(axisU);
        this.inner = inner;
        this.outer = outer;
        this.surface = surface;
        this.material = material;
    }

    public void setCenter(Vec3 c) { this.center = c; }
    public Ring noShadow() { this.castsShadow = false; return this; }

    @Override
    public boolean castsShadow() { return castsShadow; }

    @Override
    public Hit intersect(Ray ray, double tMin, double tMax) {
        double denom = normal.dot(ray.dir());
        if (Math.abs(denom) < 1e-9) return null;
        double t = center.sub(ray.origin()).dot(normal) / denom;
        if (t <= tMin || t >= tMax) return null;
        Vec3 p = ray.at(t);
        Vec3 d = p.sub(center);
        double r = d.length();
        if (r < inner || r > outer) return null;
        Vec3 n = denom < 0 ? normal : normal.mul(-1); // face the viewer
        double radial = outer > inner ? (r - inner) / (outer - inner) : 0;
        Vec3 local = new Vec3(radial, Math.atan2(d.dot(axisV), d.dot(axisU)), 0);
        double a = surface.albedo(local);
        return new Hit(t, p, n, a, surface.tint(local, a, material.tint()), material);
    }
}
