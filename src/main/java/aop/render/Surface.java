package aop.render;

/** Albedo (0 to 1) at a point on a shape, given the point in the shape's local frame. */
@FunctionalInterface
public interface Surface {
    double albedo(Vec3 local);

    /** Colour at that point, given the albedo just computed and the material's base tint. */
    default Vec3 tint(Vec3 local, double albedo, Vec3 base) { return base; }

    static Surface flat(double albedo) { return p -> albedo; }
}
