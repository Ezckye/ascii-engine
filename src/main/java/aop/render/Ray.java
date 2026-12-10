package aop.render;

/** A ray with a normalized direction. */
public record Ray(Vec3 origin, Vec3 dir) {
    public Vec3 at(double t) { return origin.add(dir.mul(t)); }
}
