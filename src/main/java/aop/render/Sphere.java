package aop.render;

/** A sphere whose surface pattern can spin about the Y axis, and which can be moved between frames. */
public final class Sphere implements Shape {
    private Vec3 center;
    private double radius;
    private final Surface surface;
    private final Material material;
    private double spin; // radians about +Y, applied to the surface pattern only
    private boolean castsShadow = true;

    public Sphere(Vec3 center, double radius, Surface surface, Material material) {
        this.center = center;
        this.radius = radius;
        this.surface = surface;
        this.material = material;
    }

    public void setSpin(double radians) { this.spin = radians; }
    public void setCenter(Vec3 c) { this.center = c; }
    public void setRadius(double r) { this.radius = r; }
    public Vec3 center() { return center; }
    public double radius() { return radius; }

    public Sphere noShadow() { this.castsShadow = false; return this; }

    @Override
    public boolean castsShadow() { return castsShadow; }

    @Override
    public Hit intersect(Ray ray, double tMin, double tMax) {
        Vec3 oc = ray.origin().sub(center);
        double b = oc.dot(ray.dir());
        double c = oc.dot(oc) - radius * radius;
        if (c > 0 && b > 0) return null; // outside and pointing away
        double disc = b * b - c;
        if (disc < 0) return null;
        double sq = Math.sqrt(disc);
        double t = -b - sq;
        if (t <= tMin || t >= tMax) {
            t = -b + sq;
            if (t <= tMin || t >= tMax) return null;
        }
        Vec3 p = ray.at(t);
        Vec3 n = p.sub(center).mul(1.0 / radius);
        double cs = Math.cos(spin), sn = Math.sin(spin);
        Vec3 local = new Vec3(n.x() * cs - n.z() * sn, n.y(), n.x() * sn + n.z() * cs);
        double a = surface.albedo(local);
        return new Hit(t, p, n, a, surface.tint(local, a, material.tint()), material);
    }

    @Override
    public boolean occludes(Ray ray, double tMin, double tMax) {
        if (!castsShadow) return false;
        Vec3 oc = ray.origin().sub(center);
        double b = oc.dot(ray.dir());
        double c = oc.dot(oc) - radius * radius;
        if (c > 0 && b > 0) return false;
        double disc = b * b - c;
        if (disc < 0) return false;
        double sq = Math.sqrt(disc);
        double t = -b - sq;
        if (t > tMin && t < tMax) return true;
        t = -b + sq;
        return t > tMin && t < tMax;
    }
}
