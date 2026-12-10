package aop.render;

import java.util.Random;
import java.util.stream.IntStream;

/**
 * Ray-traces a scene into a {@link Frame} of plain ASCII characters.
 *
 * <ol>
 *   <li>One ray per character cell. Cells on an edge (a silhouette, a terminator, surface texture) are then
 *       re-traced with a grid of sub-rays; flat cells are not, which is where most of the time is saved.</li>
 *   <li>Particles (galaxy stars, ships, belt rocks) are projected and added if nothing solid is in front.</li>
 *   <li>Bloom: cells brighter than a threshold spill a blurred glow into their neighbours.</li>
 *   <li>Flat cells pick a character from a brightness ramp. Edge cells pick the character whose ink best
 *       matches the light in the cell's four quarters, so a limb reads as / \ ' , instead of a block.</li>
 *   <li>Sky stars from a fixed catalogue fill cells that are still empty, and twinkle.</li>
 * </ol>
 * Rows render in parallel.
 */
public final class AsciiRenderer {
    /** Dark to bright. */
    static final String RAMP = " .`,:;i!lI1tfjLCJUOQ0G8%B@";
    /** Open space (nebula, glow, far stars) uses points and asterisks only, so it never looks like lettering. */
    static final String SPACE_RAMP = " .,:;=+*o#%@";
    static final int STAR_RGB = 0xB4B4C8;
    private static final double BLOOM_THRESHOLD = 0.7;
    private static final double BLOOM_STRENGTH = 0.75;
    private static final double SHAPE_CONTRAST = 0.2;

    /**
     * Ink in each quarter (top-left, top-right, bottom-left, bottom-right) of the 95 printable ASCII
     * characters from space to tilde, one hex digit each, measured once from a bold monospaced font.
     */
    private static final String QUARTERS =
            "0000433266008aa8977c922aa59d230054744456860034670053113300230671ba986669599579694a6aa759a8895a539a89ba79"
            + "23232353355555555355494279cc789adaba9585a9a9c8a5b991968aab9988773a58b8989095cc88c88baa88bb92aa9cba99a65a"
            + "88449999887799aa887899446ba663846017464866000055310036acb6a954846b9a56a96a4466dfb6885668486aa4a7935678ab"
            + "6688669966f9669f558064798656559a557744aa557755c846865686335573861034";
    private static final float[][] GLYPH = new float[95][4];
    static {
        for (int i = 0; i < 95; i++) {
            for (int q = 0; q < 4; q++) GLYPH[i][q] = Character.digit(QUARTERS.charAt(i * 4 + q), 16) / 12f;
        }
    }

    /** Sky catalogue: directions, brightness and twinkle phase of the background stars. Seeded, so fixed. */
    private static final int SKY_COUNT = 3200;
    private static final double[] SKY = new double[SKY_COUNT * 6];
    static {
        Random rng = new Random(1612);
        for (int i = 0; i < SKY_COUNT; i++) {
            Vec3 d = new Vec3(rng.nextGaussian(), rng.nextGaussian(), rng.nextGaussian()).normalize();
            SKY[i * 6] = d.x(); SKY[i * 6 + 1] = d.y(); SKY[i * 6 + 2] = d.z();
            SKY[i * 6 + 3] = Math.pow(rng.nextDouble(), 2.2);   // most stars are faint
            SKY[i * 6 + 4] = rng.nextDouble() * Math.PI * 2;    // twinkle phase
            SKY[i * 6 + 5] = rng.nextDouble();                  // warm to cool
        }
    }

    private final int cols;
    private final int rows;
    private final int samples;
    private final boolean color;
    private final double cellAspect;
    private boolean bloom = true;

    public AsciiRenderer(int cols, int rows, int samples, boolean color) {
        this(cols, rows, samples, color, 0.5);
    }

    /** @param cellAspect character cell width / height, used to keep bloom halos round */
    public AsciiRenderer(int cols, int rows, int samples, boolean color, double cellAspect) {
        if (cols < 1 || rows < 1 || samples < 1) throw new IllegalArgumentException("size and samples must be positive");
        this.cols = cols;
        this.rows = rows;
        this.samples = samples;
        this.color = color;
        this.cellAspect = cellAspect;
    }

    public AsciiRenderer bloom(boolean on) { this.bloom = on; return this; }
    public int cols() { return cols; }
    public int rows() { return rows; }

    public String render(Scene scene, Camera camera) {
        return renderFrame(scene, camera).toText(color);
    }

    public Frame renderFrame(Scene scene, Camera camera) {
        int size = cols * rows;
        float[] rgb = new float[size * 3];
        float[] cover = new float[size];   // share of rays that hit something solid
        float[] depth = new float[size];   // nearest solid hit, for hiding particles
        float[] quarter = new float[size * 4]; // brightness of each quarter of the cell
        IntStream.range(0, rows).parallel().forEach(r -> firstPass(scene, camera, r, rgb, cover, depth));
        float[] lum1 = new float[size];
        rowsInParallel(r -> {
            for (int i = r * cols, end = i + cols; i < end; i++) {
                lum1[i] = lum(rgb[i * 3], rgb[i * 3 + 1], rgb[i * 3 + 2]);
                for (int q = 0; q < 4; q++) quarter[i * 4 + q] = lum1[i];
            }
        });
        if (samples > 1) {
            float[] cover1 = cover.clone();
            IntStream.range(0, rows).parallel().forEach(r -> refine(scene, camera, r, rgb, cover, quarter, lum1, cover1));
        }
        splat(scene, camera, rgb, quarter, depth);
        if (bloom) {
            float[] glow = glowOf(rgb);
            rowsInParallel(r -> {
                for (int i = r * cols, end = i + cols; i < end; i++) {
                    float gl = lum(glow[i * 3], glow[i * 3 + 1], glow[i * 3 + 2]) * 0.9f;
                    for (int ch = 0; ch < 3; ch++) rgb[i * 3 + ch] += glow[i * 3 + ch] * 0.9f;
                    for (int q = 0; q < 4; q++) quarter[i * 4 + q] += gl;
                }
            });
        }
        Frame frame = new Frame(cols, rows);
        // Each cell is worked out from its own numbers alone, so rows can be done side by side.
        rowsInParallel(r -> { for (int c = 0; c < cols; c++) toCell(frame, c, r, rgb, cover, quarter); });
        if (scene.sky()) sky(frame, camera, scene.time());
        return frame;
    }

    private void rowsInParallel(java.util.function.IntConsumer row) {
        IntStream.range(0, rows).parallel().forEach(row);
    }

    private void firstPass(Scene scene, Camera camera, int r, float[] rgb, float[] cover, float[] depth) {
        double[] t = new double[1];
        for (int c = 0; c < cols; c++) {
            Ray ray = camera.rayAt(c + 0.5, r + 0.5, cols, rows);
            Vec3 col = scene.shade(ray, t);
            int cell = r * cols + c, i = cell * 3;
            if (col != null) {
                cover[cell] = 1;
                depth[cell] = (float) t[0];
            } else {
                col = scene.background(ray.dir());
                depth[cell] = Float.MAX_VALUE;
            }
            rgb[i] = (float) col.x(); rgb[i + 1] = (float) col.y(); rgb[i + 2] = (float) col.z();
        }
    }

    /** Re-traces cells that differ from a neighbour with samples x samples rays. */
    private void refine(Scene scene, Camera camera, int r, float[] rgb, float[] cover, float[] quarter,
                        float[] lum1, float[] cover1) {
        for (int c = 0; c < cols; c++) {
            int cell = r * cols + c;
            if (!isEdge(c, r, lum1, cover1)) continue;
            double sr = 0, sg = 0, sb = 0;
            float[] q = new float[4];
            int[] qn = new int[4];
            int hits = 0;
            for (int sy = 0; sy < samples; sy++) {
                for (int sx = 0; sx < samples; sx++) {
                    double u = c + (sx + 0.5) / samples, v = r + (sy + 0.5) / samples;
                    Ray ray = camera.rayAt(u, v, cols, rows);
                    Vec3 col = scene.shade(ray);
                    if (col != null) hits++;
                    else col = scene.background(ray.dir());
                    sr += col.x(); sg += col.y(); sb += col.z();
                    int qi = (sy * 2 / samples) * 2 + sx * 2 / samples;
                    q[qi] += lum((float) col.x(), (float) col.y(), (float) col.z());
                    qn[qi]++;
                }
            }
            int n = samples * samples, i = cell * 3;
            rgb[i] = (float) (sr / n); rgb[i + 1] = (float) (sg / n); rgb[i + 2] = (float) (sb / n);
            cover[cell] = hits / (float) n;
            for (int k = 0; k < 4; k++) quarter[cell * 4 + k] = q[k] / qn[k];
        }
    }

    private boolean isEdge(int c, int r, float[] lum1, float[] cover1) {
        int cell = r * cols + c;
        float l = lum1[cell], cv = cover1[cell];
        if (c > 0 && differs(l, cv, lum1[cell - 1], cover1[cell - 1])) return true;
        if (c < cols - 1 && differs(l, cv, lum1[cell + 1], cover1[cell + 1])) return true;
        if (r > 0 && differs(l, cv, lum1[cell - cols], cover1[cell - cols])) return true;
        return r < rows - 1 && differs(l, cv, lum1[cell + cols], cover1[cell + cols]);
    }

    private static boolean differs(float l, float cv, float l2, float cv2) {
        return cv != cv2 || Math.abs(l - l2) > 0.05f;
    }

    /** Adds the scene's particles, each into the quarter-cell it lands in, unless something solid is nearer. */
    private void splat(Scene scene, Camera camera, float[] rgb, float[] quarter, float[] depth) {
        if (scene.particles().isEmpty()) return;
        double time = scene.time(), ref = scene.particleRef();
        Vec3 eye = camera.position();
        Vec3[] where = scene.particlePositions();
        java.util.List<Particle> all = scene.particles();
        for (int n = 0; n < where.length; n++) {
            Particle p = all.get(n);
            Vec3 at = where[n];
            double[] xy = camera.project(at, cols, rows);
            if (xy == null || xy[0] < 0 || xy[1] < 0 || xy[0] >= cols || xy[1] >= rows) continue;
            int c = (int) xy[0], r = (int) xy[1], cell = r * cols + c;
            double d = at.sub(eye).length();
            if (d >= depth[cell]) continue;
            double near = Math.max(0.35, Math.min(3, ref / d));
            float g = (float) (p.gainAt(time) * near);
            Vec3 col = p.color();
            rgb[cell * 3] += (float) col.x() * g;
            rgb[cell * 3 + 1] += (float) col.y() * g;
            rgb[cell * 3 + 2] += (float) col.z() * g;
            float l = lum((float) col.x(), (float) col.y(), (float) col.z()) * g;
            int q = ((xy[1] - r) >= 0.5 ? 2 : 0) + ((xy[0] - c) >= 0.5 ? 1 : 0);
            for (int k = 0; k < 4; k++) quarter[cell * 4 + k] += k == q ? l * 1.9f : l * 0.7f;
        }
    }

    /** Bright-pass, then three box-blur passes each way (close to a Gaussian), wider across than down as cells are tall. */
    private float[] glowOf(float[] rgb) {
        int size = cols * rows;
        float[] bright = new float[size * 3];
        rowsInParallel(r -> {
            for (int i = r * cols, end = i + cols; i < end; i++) {
                float l = lum(rgb[i * 3], rgb[i * 3 + 1], rgb[i * 3 + 2]);
                if (l > BLOOM_THRESHOLD) {
                    float k = Math.min(2.5f, l - (float) BLOOM_THRESHOLD) / l;
                    for (int ch = 0; ch < 3; ch++) bright[i * 3 + ch] = rgb[i * 3 + ch] * k;
                }
            }
        });
        int ry = Math.max(1, (int) Math.round(Math.max(cols, rows) / 70.0));
        int rx = Math.max(1, (int) Math.round(ry / cellAspect));
        float[] g = bright;
        for (int pass = 0; pass < 3; pass++) g = blur(blur(g, rx, true), ry, false);
        float[] out = g;
        rowsInParallel(r -> { for (int i = r * cols * 3, end = i + cols * 3; i < end; i++) out[i] *= (float) (BLOOM_STRENGTH * 2.5); });
        return out;
    }

    /** Running-sum box blur: cost does not grow with the radius. */
    private float[] blur(float[] src, int radius, boolean horizontal) {
        float[] dst = new float[src.length];
        float norm = 1f / (2 * radius + 1);
        int lines = horizontal ? rows : cols, len = horizontal ? cols : rows;
        IntStream.range(0, lines).parallel().forEach(line -> {
            float a = 0, b = 0, d = 0;
            for (int k = -radius; k < len + radius; k++) {
                int in = k + radius, out = k - radius - 1;
                if (in < len) {
                    int j = (horizontal ? line * cols + in : in * cols + line) * 3;
                    a += src[j]; b += src[j + 1]; d += src[j + 2];
                }
                if (out >= 0 && out < len) {
                    int j = (horizontal ? line * cols + out : out * cols + line) * 3;
                    a -= src[j]; b -= src[j + 1]; d -= src[j + 2];
                }
                if (k >= 0 && k < len) {
                    int i = (horizontal ? line * cols + k : k * cols + line) * 3;
                    dst[i] = Math.max(0, a) * norm; dst[i + 1] = Math.max(0, b) * norm; dst[i + 2] = Math.max(0, d) * norm;
                }
            }
        });
        return dst;
    }

    private void toCell(Frame frame, int c, int r, float[] rgb, float[] cover, float[] quarter) {
        int cell = r * cols + c, i = cell * 3;
        double rr = Math.min(1, rgb[i]), gg = Math.min(1, rgb[i + 1]), bb = Math.min(1, rgb[i + 2]);
        double lum = lum((float) rr, (float) gg, (float) bb);
        boolean empty = cover[cell] == 0;
        if (empty && lum < 0.035) {
            frame.set(c, r, ' ', Frame.NO_COLOR);
            return;
        }
        float lo = 1, hi = 0;
        float[] t = new float[4];
        for (int q = 0; q < 4; q++) {
            t[q] = tone(quarter[cell * 4 + q]);
            lo = Math.min(lo, t[q]);
            hi = Math.max(hi, t[q]);
        }
        char ch = empty ? SPACE_RAMP.charAt(Math.round(tone((float) lum) * (SPACE_RAMP.length() - 1)))
                : hi - lo > SHAPE_CONTRAST ? shaped(t)
                : RAMP.charAt(Math.round(tone((float) lum) * (RAMP.length() - 1)));
        if (!empty) frame.markSolid(c, r);
        if (ch == ' ' && empty) ch = '.';
        // Colour carries hue; normalise it so dim cells still show their hue legibly.
        // Open space (nebula, glow, far stars) is kept dimmer so it sits behind solid things.
        double peak = Math.max(rr, Math.max(gg, bb));
        double level = empty ? Math.min(1, 0.3 + lum * 1.4) : Math.min(1, 0.35 + lum);
        double k = peak > 0 ? level / peak : 0;
        int packed = (int) (rr * k * 255) << 16 | (int) (gg * k * 255) << 8 | (int) (bb * k * 255);
        frame.set(c, r, ch, packed);
    }

    private static float tone(float lum) { return (float) Math.pow(Math.max(0, Math.min(1, lum)), 0.75); }

    /** The printable character whose ink in each quarter is closest to the wanted brightness there. */
    private static char shaped(float[] t) {
        int best = 0;
        float bestErr = Float.MAX_VALUE;
        for (int g = 0; g < 95; g++) {
            float[] ink = GLYPH[g];
            float e = 0;
            for (int q = 0; q < 4; q++) {
                float d = t[q] - Math.min(1, ink[q]);
                e += d * d;
            }
            if (e < bestErr) { bestErr = e; best = g; }
        }
        return (char) (32 + best);
    }

    /** Background stars, fixed in the sky so they slide as the camera turns, with a slow twinkle. */
    private void sky(Frame frame, Camera camera, double time) {
        Vec3 eye = camera.position();
        for (int s = 0; s < SKY_COUNT; s++) {
            Vec3 far = eye.add(new Vec3(SKY[s * 6], SKY[s * 6 + 1], SKY[s * 6 + 2]).mul(1e5));
            double[] xy = camera.project(far, cols, rows);
            if (xy == null || xy[0] < 0 || xy[1] < 0 || xy[0] >= cols || xy[1] >= rows) continue;
            int c = (int) xy[0], r = (int) xy[1];
            if (!frame.open(c, r)) continue;
            double b = SKY[s * 6 + 3] * (0.8 + 0.2 * Math.sin(time * 1.7 + SKY[s * 6 + 4]));
            char ch = b > 0.62 ? '*' : b > 0.36 ? '+' : b > 0.1 ? '.' : ',';
            double warm = SKY[s * 6 + 5], v = 95 + 150 * Math.min(1, b * 1.4);
            int rgb = (int) (v * (0.8 + 0.2 * warm)) << 16 | (int) (v * 0.85) << 8 | (int) (v * (1 - 0.25 * warm));
            frame.set(c, r, ch, rgb);
        }
    }

    private static float lum(float r, float g, float b) { return 0.2126f * r + 0.7152f * g + 0.0722f * b; }
}
