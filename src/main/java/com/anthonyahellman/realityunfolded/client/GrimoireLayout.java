package com.anthonyahellman.realityunfolded.client;

/** Geometry in Minecraft's scaled GUI units, independent of framebuffer size and canvas zoom. */
public record GrimoireLayout(Rect header, Rect words, Rect canvas, Rect details, Rect footer,
                             Rect search, Rect categories, Rect wordList,
                             Rect inspectorText, Rect parameter, Rect inspectorActions,
                             Rect name, Rect revert, Rect save, Rect activate, Rect status, Rect slots) {
    public static final int MIN_WIDE_WIDTH = 640;
    public static final int ROW_HEIGHT = 18;
    public enum Panel { NONE, WORDS, DETAILS }

    public static GrimoireLayout calculate(int width, int height, boolean wordsOpen,
                                           boolean detailsOpen, Panel lastPanel) {
        // Minecraft normally bounds GUI scale to at least 320x240; also handle short windows.
        int w = Math.max(1, width), h = Math.max(1, height);
        int top = Math.min(24, h / 5);
        int bottom = Math.min(60, h / 3);
        int end = h - bottom;
        boolean wide = isWide(w);
        if (!wide && wordsOpen && detailsOpen) {
            wordsOpen = lastPanel != Panel.DETAILS;
            detailsOpen = !wordsOpen;
        }
        int left = wordsOpen ? Math.min(wide ? 184 : 150, w / 3) : 0;
        int right = detailsOpen ? Math.min(wide ? 212 : 166, w * 2 / 5) : 0;
        // Preserve useful canvas space at high GUI scale: at 320 units, >=192 units remain.
        Rect header = new Rect(0, 0, w, top);
        Rect words = new Rect(0, top, left, end - top);
        Rect canvas = new Rect(left, top, w - left - right, end - top);
        Rect details = new Rect(w - right, top, right, end - top);
        Rect footer = new Rect(0, end, w, bottom);
        int searchHeight = Math.min(18, words.h / 3);
        int categoryHeight = Math.min(18, words.h / 3);
        Rect search = words.slice(4, 4, Math.max(0, left - 8), searchHeight);
        Rect categories = words.slice(4, 6 + searchHeight, Math.max(0, left - 8), categoryHeight);
        int listY = 10 + searchHeight + categoryHeight;
        Rect wordList = words.slice(4, listY, Math.max(0, left - 8), Math.max(0, words.h - listY - 4));
        int actionsHeight = Math.min(18, details.h / 4);
        int paramHeight = Math.min(20, details.h / 4);
        Rect inspectorActions = details.slice(4, details.h - actionsHeight - 4, Math.max(0, right - 8), actionsHeight);
        Rect parameter = details.slice(4, details.h - actionsHeight - paramHeight - 6,
            Math.max(0, right - 8), paramHeight);
        Rect inspectorText = details.slice(4, 4, Math.max(0, right - 8), Math.max(0, parameter.y - details.y - 8));
        int row = Math.min(18, bottom / 3);
        int gap = Math.min(4, w / 20);
        int available = Math.max(0, w - gap * 5);
        int revertW = Math.min(48, available / 6);
        int saveW = Math.min(52, available / 5);
        int activeW = Math.min(90, available / 3);
        Rect name = footer.slice(gap, 2, available - revertW - saveW - activeW, row);
        Rect revert = footer.slice(name.right() + gap, 2, revertW, row);
        Rect save = footer.slice(revert.right() + gap, 2, saveW, row);
        Rect activate = footer.slice(save.right() + gap, 2, activeW, row);
        Rect status = footer.slice(gap, 3 + row, Math.max(0, w - 2 * gap), Math.max(0, bottom - 2 * row - 7));
        Rect slots = footer.slice(gap, bottom - row - 2, Math.max(0, w - 2 * gap), row);
        return new GrimoireLayout(header, words, canvas, details, footer, search, categories, wordList,
            inspectorText, parameter, inspectorActions, name, revert, save, activate, status, slots);
    }

    public static boolean isWide(int width) { return width >= MIN_WIDE_WIDTH; }
    public int visibleRows() { return wordList.h / ROW_HEIGHT; }

    /** Header navigation and canvas tools are mutually disjoint even in compact mode. */
    public Rect[] headerButtons() {
        int w = header.w, h = Math.max(0, header.h - 4);
        int side = Math.min(62, w / 6);
        int gap = 2;
        // Words / Undo / Redo / Zoom out / Fit / Zoom in / Check / Details
        int[] weights = {32, 32, 18, 30, 18, 42};
        int total = 172;
        int band = Math.min(total + 5 * gap, Math.max(0, w - 2 * side - 8));
        int content = Math.max(0, band - 5 * gap);
        Rect[] buttons = new Rect[8];
        buttons[0] = header.slice(2, 2, side, h);
        int used = 0;
        int left = (w - band) / 2;
        for (int i = 0; i < weights.length; i++) {
            int next = used + weights[i];
            int x = left + (used * content / total) + i * gap;
            int width = next * content / total - used * content / total;
            buttons[i + 1] = header.slice(x, 2, width, h);
            used = next;
        }
        buttons[7] = header.slice(w - side - 2, 2, side, h);
        return buttons;
    }

    public Rect slot(int index, int count) {
        int start = index * slots.w / count;
        int next = (index + 1) * slots.w / count;
        return slots.slice(start, 0, Math.max(0, next - start - 2), slots.h);
    }

    public record Rect(int x, int y, int w, int h) {
        public int right() { return x + w; }
        public int bottom() { return y + h; }
        public boolean contains(double px, double py) {
            return px >= x && py >= y && px < right() && py < bottom();
        }
        public boolean visible() { return w > 0 && h > 0; }
        public boolean overlaps(Rect other) {
            return visible() && other.visible() && x < other.right() && right() > other.x
                && y < other.bottom() && bottom() > other.y;
        }
        public Rect slice(int dx, int dy, int sw, int sh) {
            int sx = Math.max(0, Math.min(w, dx)), sy = Math.max(0, Math.min(h, dy));
            return new Rect(x + sx, y + sy, Math.max(0, Math.min(w - sx, sw)), Math.max(0, Math.min(h - sy, sh)));
        }
    }
}
