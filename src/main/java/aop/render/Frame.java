package aop.render;

/** A rendered character grid with an optional colour per cell, plus text overlays such as labels. */
public final class Frame {
    public static final int NO_COLOR = -1;
    private final char[][] chars;
    private final int[][] rgb;
    private final boolean[][] solid; // something solid is here, even if it is too dark to draw
    private final int cols, rows;

    Frame(int cols, int rows) {
        this.cols = cols;
        this.rows = rows;
        this.chars = new char[rows][cols];
        this.rgb = new int[rows][cols];
        this.solid = new boolean[rows][cols];
    }

    void set(int col, int row, char ch, int color) {
        chars[row][col] = ch;
        rgb[row][col] = color;
    }

    void markSolid(int col, int row) { solid[row][col] = true; }

    /** True where nothing is drawn and nothing solid is hidden in the dark: free for stars and overlays. */
    public boolean open(int col, int row) { return chars[row][col] == ' ' && !solid[row][col]; }

    public int cols() { return cols; }
    public int rows() { return rows; }
    public char charAt(int col, int row) { return chars[row][col]; }
    public int colorAt(int col, int row) { return rgb[row][col]; }

    /** Writes text starting at (col, row), clipped to the frame. */
    public void overlay(int col, int row, String text, int color) {
        if (row < 0 || row >= rows) return;
        for (int i = 0; i < text.length(); i++) {
            int c = col + i;
            if (c >= 0 && c < cols) set(c, row, text.charAt(i), color);
        }
    }

    /** Text with or without 24-bit ANSI colour; lines end with a newline. */
    public String toText(boolean color) {
        StringBuilder sb = new StringBuilder(rows * cols * (color ? 8 : 1));
        for (int r = 0; r < rows; r++) {
            int last = NO_COLOR;
            for (int c = 0; c < cols; c++) {
                char ch = chars[r][c];
                int col = rgb[r][c];
                if (color && ch != ' ' && col != NO_COLOR && col != last) {
                    sb.append("\u001b[38;2;").append(col >> 16 & 255).append(';')
                      .append(col >> 8 & 255).append(';').append(col & 255).append('m');
                    last = col;
                }
                sb.append(ch);
            }
            if (color) sb.append("\u001b[0m");
            sb.append('\n');
        }
        return sb.toString();
    }
}
