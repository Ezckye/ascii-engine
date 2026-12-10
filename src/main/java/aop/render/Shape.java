package aop.render;

/** Anything a ray can hit. */
public interface Shape {
    /** The nearest hit with t in (tMin, tMax), or null. */
    Hit intersect(Ray ray, double tMin, double tMax);

    /** Glowing things (suns, Gate horizons) do not block starlight. */
    default boolean castsShadow() { return true; }

    /** Whether this shape blocks light along the ray within (tMin, tMax). */
    default boolean occludes(Ray ray, double tMin, double tMax) {
        return castsShadow() && intersect(ray, tMin, tMax) != null;
    }
}
