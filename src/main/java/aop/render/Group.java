package aop.render;

import java.util.ArrayList;
import java.util.List;

/**
 * Shapes that move and scale together: a planet with its moons, Gates and stations, carried around its star.
 * Children are in the group's local frame; a bounding sphere lets most rays skip the whole group.
 */
public final class Group implements Shape {
    private final List<Shape> list = new ArrayList<>();
    private Shape[] children = new Shape[0]; // the same shapes as an array: the inner loop runs for every ray
    private boolean hidden;
    private Vec3 offset = Vec3.ZERO;
    private double scale = 1;
    private Vec3 boundCenter = Vec3.ZERO;
    private double boundRadius = Double.MAX_VALUE;

    public Group add(Shape s) { list.add(s); children = list.toArray(new Shape[0]); return this; }
    /** A hidden group is skipped by every ray: for things that are sometimes not there at all. */
    public void setHidden(boolean h) { this.hidden = h; }
    public boolean hidden() { return hidden; }
    public void setOffset(Vec3 o) { this.offset = o; }
    public void setScale(double s) { this.scale = s; }
    public Vec3 offset() { return offset; }
    public double scale() { return scale; }

    /** Local-frame sphere that contains every child. */
    public void setBounds(Vec3 center, double radius) { this.boundCenter = center; this.boundRadius = radius; }

    public Vec3 toWorld(Vec3 local) { return offset.add(local.mul(scale)); }

    private Ray toLocal(Ray ray) {
        if (hidden) return null;
        Vec3 ro = ray.origin(), rd = ray.dir();
        double inv = 1 / scale;
        double lx = (ro.x() - offset.x()) * inv, ly = (ro.y() - offset.y()) * inv, lz = (ro.z() - offset.z()) * inv;
        double ox = lx - boundCenter.x(), oy = ly - boundCenter.y(), oz = lz - boundCenter.z();
        double b = ox * rd.x() + oy * rd.y() + oz * rd.z(), c = ox * ox + oy * oy + oz * oz - boundRadius * boundRadius;
        if (c > 0 && (b > 0 || b * b - c < 0)) return null;
        if (scale == 1 && offset == Vec3.ZERO) return ray;
        return new Ray(new Vec3(lx, ly, lz), rd);
    }

    @Override
    public Hit intersect(Ray ray, double tMin, double tMax) {
        Ray local = toLocal(ray);
        if (local == null) return null;
        Hit best = null;
        double closest = tMax / scale;
        Shape[] all = children;
        double lo = tMin / scale;
        for (int i = 0; i < all.length; i++) {
            Hit h = all[i].intersect(local, lo, closest);
            if (h != null) { best = h; closest = h.t(); }
        }
        if (best == null) return null;
        if (local == ray) return best;
        return new Hit(best.t() * scale, toWorld(best.point()), best.normal(), best.albedo(), best.tint(), best.material());
    }

    @Override
    public boolean occludes(Ray ray, double tMin, double tMax) {
        Ray local = toLocal(ray);
        if (local == null) return false;
        Shape[] all = children;
        double lo = tMin / scale, hi = tMax / scale;
        for (int i = 0; i < all.length; i++) if (all[i].occludes(local, lo, hi)) return true;
        return false;
    }
}
