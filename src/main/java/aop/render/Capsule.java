package aop.render;

/** A cylinder with rounded ends between two points: an orbital elevator, a tower, a hull. */
public final class Capsule implements Shape {
    private Vec3 a, b;
    private final double radius;
    private final Material material;

    public Capsule(Vec3 a, Vec3 b, double radius, Material material) {
        this.a = a;
        this.b = b;
        this.radius = radius;
        this.material = material;
        bound();
    }

    // A sphere round the whole capsule: most rays miss it, and are turned away with a few multiplications.
    private double mx, my, mz, bound2;

    private void bound() {
        mx = (a.x() + b.x()) / 2; my = (a.y() + b.y()) / 2; mz = (a.z() + b.z()) / 2;
        double r = b.sub(a).length() / 2 + radius;
        bound2 = r * r;
    }

    /** Moves the capsule, for structures that turn with a planet. */
    public void setEnds(Vec3 a, Vec3 b) { this.a = a; this.b = b; bound(); }

    @Override
    public Hit intersect(Ray ray, double tMin, double tMax) {
        Vec3 ro = ray.origin(), rd = ray.dir();
        double ox = ro.x() - mx, oy = ro.y() - my, oz = ro.z() - mz;
        double along = ox * rd.x() + oy * rd.y() + oz * rd.z(), out = ox * ox + oy * oy + oz * oz - bound2;
        if (out > 0 && (along > 0 || along * along - out < 0)) return null;
        Vec3 ba = b.sub(a), oa = ro.sub(a);
        double baba = ba.dot(ba), bard = ba.dot(rd), baoa = ba.dot(oa), rdoa = rd.dot(oa), oaoa = oa.dot(oa);
        double qa = baba - bard * bard;
        double qb = baba * rdoa - baoa * bard;
        double qc = baba * oaoa - baoa * baoa - radius * radius * baba;
        if (Math.abs(qa) > 1e-12) {
            double h = qb * qb - qa * qc;
            if (h < 0) return null;
            double t = (-qb - Math.sqrt(h)) / qa;
            double y = baoa + t * bard;
            if (y > 0 && y < baba && t > tMin && t < tMax) {
                Vec3 p = ray.at(t);
                Vec3 n = oa.add(rd.mul(t)).sub(ba.mul(y / baba)).mul(1 / radius);
                return new Hit(t, p, n, 0.9, material.tint(), material);
            }
        }
        // End caps: spheres at a and b.
        Hit best = null;
        for (Vec3 cap : new Vec3[]{a, b}) {
            Vec3 oc = ro.sub(cap);
            double cb = rd.dot(oc), cc = oc.dot(oc) - radius * radius, h2 = cb * cb - cc;
            if (h2 < 0) continue;
            double t = -cb - Math.sqrt(h2);
            if (t > tMin && t < tMax && (best == null || t < best.t())) {
                Vec3 p = ray.at(t);
                best = new Hit(t, p, p.sub(cap).mul(1 / radius), 0.9, material.tint(), material);
            }
        }
        return best;
    }
}
