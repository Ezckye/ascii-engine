package aop.render;

/** An orbit camera: a target, a distance, and two angles. Easy to interpolate for fly-in transitions. */
public record View(Vec3 target, double theta, double phi, double dist) {
    static final double MAX_PHI = 1.35;

    /** The view looking from {@code eye} at {@code target}. */
    public static View looking(Vec3 eye, Vec3 target) {
        Vec3 off = eye.sub(target);
        double d = off.length();
        return new View(target, Math.atan2(off.x(), -off.z()), Math.asin(off.y() / d), d);
    }

    public Vec3 eye() {
        double cp = Math.cos(phi);
        return target.add(new Vec3(Math.sin(theta) * cp, Math.sin(phi), -Math.cos(theta) * cp).mul(dist));
    }

    public Camera camera(double cellAspect) { return new Camera(eye(), target, 60, cellAspect); }

    public View orbit(double dTheta, double dPhi) {
        return new View(target, theta + dTheta, Math.max(-MAX_PHI, Math.min(MAX_PHI, phi + dPhi)), dist);
    }

    public View zoom(double factor, double minDist, double maxDist) {
        return new View(target, theta, phi, Math.max(minDist, Math.min(maxDist, dist * factor)));
    }

    public View withTarget(Vec3 t, double d) { return new View(t, theta, phi, d); }

    /** Eased blend from a to b at t in 0..1: target and angles linearly, distance in log space. */
    public static View blend(View a, View b, double t) {
        double e = t * t * (3 - 2 * t);
        double dTheta = Math.IEEEremainder(b.theta - a.theta, 2 * Math.PI); // shortest way round
        return new View(
                a.target.add(b.target.sub(a.target).mul(e)),
                a.theta + dTheta * e,
                a.phi + (b.phi - a.phi) * e,
                Math.exp(Math.log(a.dist) + (Math.log(b.dist) - Math.log(a.dist)) * e));
    }
}
