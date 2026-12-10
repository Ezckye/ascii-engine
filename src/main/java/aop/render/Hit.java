package aop.render;

/** The nearest intersection of a ray with a shape. tint is the surface colour at that point. */
public record Hit(double t, Vec3 point, Vec3 normal, double albedo, Vec3 tint, Material material) {}
