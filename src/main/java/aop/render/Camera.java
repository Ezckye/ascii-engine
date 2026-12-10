package aop.render;

/**
 * Perspective pinhole camera. Terminal cells are about twice as tall as wide,
 * so the vertical extent is scaled by {@code cellAspect} to keep spheres round.
 */
public final class Camera {
    private final Vec3 position;
    private final Vec3 forward, right, up;
    private final double tanHalfFov;
    private final double cellAspect;

    public Camera(Vec3 position, Vec3 lookAt, double fovDegrees, double cellAspect) {
        this.position = position;
        this.forward = lookAt.sub(position).normalize();
        Vec3 worldUp = Math.abs(forward.y()) > 0.99 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
        this.right = worldUp.cross(forward).normalize(); // screen right = +x when looking down +z
        this.up = forward.cross(right).normalize();
        this.tanHalfFov = Math.tan(Math.toRadians(fovDegrees) / 2);
        this.cellAspect = cellAspect;
    }

    /** Ray through the centre of cell (col, row) of a cols x rows grid. */
    public Ray rayFor(int col, int row, int cols, int rows) {
        return rayAt(col + 0.5, row + 0.5, cols, rows);
    }

    /** Ray through a point in grid coordinates (x in 0..cols, y in 0..rows), for supersampling. */
    public Ray rayAt(double x, double y, int cols, int rows) {
        double u = (x / cols * 2 - 1) * tanHalfFov;
        double v = (1 - y / rows * 2) * tanHalfFov * rows / (double) cols / cellAspect;
        Vec3 dir = forward.add(right.mul(u)).add(up.mul(v)).normalize();
        return new Ray(position, dir);
    }

    public Vec3 position() { return position; }

    /** Grid position (col, row) where a world point appears, or null if it is behind the camera. */
    public double[] project(Vec3 p, int cols, int rows) {
        Vec3 d = p.sub(position);
        double z = d.dot(forward);
        if (z <= 1e-6) return null;
        double u = d.dot(right) / z, v = d.dot(up) / z;
        double x = (u / tanHalfFov + 1) / 2 * cols;
        double y = (1 - v / (tanHalfFov * rows / (double) cols / cellAspect)) / 2 * rows;
        return new double[]{x, y};
    }
}
