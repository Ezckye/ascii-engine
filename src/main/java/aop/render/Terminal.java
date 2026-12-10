package aop.render;

import java.util.Locale;

/** Best-effort check for ANSI escape support (colour, cursor moves). */
final class Terminal {
    private Terminal() {}

    static boolean supportsAnsi() {
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        if (!windows) return !"dumb".equals(System.getenv("TERM"));
        // Classic Windows console needs a registry switch for ANSI; Windows Terminal, VS Code, ConEmu
        // and Git Bash support it and announce themselves through these variables.
        return System.getenv("WT_SESSION") != null
                || System.getenv("TERM_PROGRAM") != null
                || System.getenv("ConEmuANSI") != null
                || System.getenv("TERM") != null;
    }
}
