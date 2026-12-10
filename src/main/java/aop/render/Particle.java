package aop.render;

/**
 * A point of light drawn without ray tracing: a galaxy star, a ship on a Gate lane, a belt rock.
 * Thousands are cheap. Hidden when something solid is nearer along the same line of sight.
 *
 * @param pos    base position
 * @param color  colour, channels 0 to 1
 * @param gain   brightness added to the cell it lands in
 * @param phase  twinkle phase, or a negative value for a steady light
 * @param mover  where it is at a given time, or null if it stays at pos
 */
public record Particle(Vec3 pos, Vec3 color, double gain, double phase, Mover mover) {
    @FunctionalInterface
    public interface Mover { Vec3 at(Vec3 base, double time); }

    public Vec3 at(double time) { return mover == null ? pos : mover.at(pos, time); }

    public double gainAt(double time) {
        return phase < 0 ? gain : gain * (0.72 + 0.28 * Math.sin(time * 2.6 + phase));
    }
}
