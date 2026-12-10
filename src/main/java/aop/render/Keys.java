package aop.render;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Keyboard input. On macOS and Linux the terminal is switched to single-key mode with stty, so
 * every key acts at once (arrow keys too). Elsewhere, or if stty fails, keys are typed and sent with
 * Enter, and a line like "aaa" counts as three presses.
 */
final class Keys implements AutoCloseable {
    private final boolean raw;
    private final String saved;
    private final BufferedReader lines;

    Keys() {
        String saved = null;
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        if (!windows && System.console() != null) {
            saved = stty("-g");
            if (saved != null && stty("-icanon", "-echo", "min", "1") == null) saved = null;
        }
        this.saved = saved;
        this.raw = saved != null;
        this.lines = raw ? null : new BufferedReader(new InputStreamReader(System.in));
    }

    boolean singleKey() { return raw; }

    /** Next batch of key names ("1", "a", "left", ...), or null when input has ended. */
    List<String> next() throws IOException {
        List<String> keys = new ArrayList<>();
        if (raw) {
            int c = System.in.read();
            if (c < 0) return null;
            if (c == 27) {
                pause();
                if (System.in.available() >= 2 && System.in.read() == '[') {
                    switch (System.in.read()) {
                        case 'A' -> keys.add("up");
                        case 'B' -> keys.add("down");
                        case 'C' -> keys.add("right");
                        case 'D' -> keys.add("left");
                        default -> { }
                    }
                } else {
                    keys.add("b"); // Esc alone goes back
                }
            } else if (c == 127 || c == 8) {
                keys.add("b");
            } else {
                keys.add(String.valueOf((char) c).toLowerCase(Locale.ROOT));
            }
            return keys;
        }
        String line = lines.readLine();
        if (line == null) return null;
        for (char ch : line.trim().toLowerCase(Locale.ROOT).toCharArray()) {
            if (ch != ' ') keys.add(String.valueOf(ch));
        }
        if (keys.isEmpty()) keys.add("enter");
        return keys;
    }

    @Override
    public void close() {
        if (saved != null) stty(saved);
    }

    private static void pause() {
        try { Thread.sleep(15); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** Runs stty against the real terminal; returns its output, or null on failure. */
    private static String stty(String... args) {
        try {
            List<String> cmd = new ArrayList<>(List.of("stty"));
            cmd.addAll(List.of(args));
            Process p = new ProcessBuilder(cmd).redirectInput(new File("/dev/tty"))
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            String out = new String(p.getInputStream().readAllBytes()).trim();
            return p.waitFor() == 0 ? out : null;
        } catch (IOException | InterruptedException | RuntimeException e) {
            return null;
        }
    }
}
