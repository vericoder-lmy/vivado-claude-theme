package vskin;

import java.util.*;

/** One theme: turns every colour of the original light interface into a colour of the theme. Works in OKLab, so that contrast stays even.
    INV = normal interface (white -> background, black -> text), KEEP = parts that are dark in the original (device view, waveforms, dark headers). */
public final class Tone {
    public static final int INV = 0, KEEP = 1; // + 2 for pictures: their middle blue is a filled area or an icon, not a link
    public static final int WAVE = 4;          // + 4 in the waveform window: the usual green of the signals -> accent (red X, blue Z and colours chosen by the user stay)
    public static final int AREA = 8;          // + 8 for large pictures and gradients (block diagram and pin table of the ZYNQ window): bright coloured boxes carry dark text, so they are areas; green -> accent
    final String id, name; final boolean dark; final double[] bg, fg, accent, link, icon; final long[][] cache = new long[16][];

    Tone(String id, String name, boolean dark, int bg, int fg, int accent, int link, int icon) { this.id = id; this.name = name; this.dark = dark; this.bg = lab(bg); this.fg = lab(fg); this.accent = lab(accent); this.link = lab(link); this.icon = lab(icon); }

    public static final Map<String, Tone> ALL = new LinkedHashMap<>();
    static void add(Tone t) { ALL.put(t.id, t); }
    static {
        // Claude colours: background, text, accent (clay), links, icons
        add(new Tone("claude-dark", "Claude 深色", true, 0x1F1E1D, 0xFAF9F5, 0xD97757, 0x7FAAD4, 0xE8DCCB));
        add(new Tone("claude-light", "Claude 浅色", false, 0xFAF9F5, 0x141413, 0xD97757, 0xB4532F, 0x6B4636));
    }

    static double ss(double a, double b, double x) { x = Math.max(0, Math.min(1, (x - a) / (b - a))); return x * x * (3 - 2 * x); }
    static double mix(double a, double b, double k) { return a + (b - a) * k; }

    public int map(int argb, int mode) {
        int rgb = argb & 0xffffff, h = (rgb * 0x9E3779B1) >>> 17; long[] m = cache[mode]; if (m == null) cache[mode] = m = new long[1 << 15]; long e = m[h]; if ((int) (e >>> 32) == (rgb | 0x1000000)) return argb & 0xff000000 | (int) e & 0xffffff;
        int r = calc(rgb, mode) & 0xffffff; m[h] = (long) (rgb | 0x1000000) << 32 | r; return argb & 0xff000000 | r;
    }

    /** single colours with a meaning of their own: frame of the active window */
    static final int FOCUS = 0x4A7CCE;

    /** blue of a chart (ignored clock pairs): stays blue in the light theme, otherwise it looks like the red of the unsafe ones */
    static final int CHART_BLUE = 0x149BFF;

    /** the coloured panels of the start page: green (Quick Start) -> accent, light blue (Tasks, Learning Center) -> quiet card */
    public static final int GREEN = 0x4D807F, SKY = 0x9CC9DF;
    double[] panel(int which) { return which == GREEN ? new double[]{accent[0] - (dark ? .035 : 0), accent[1], accent[2]} : lab(dark ? 0x35322E : 0xEAE7DD); }
    /** a pixel of the pictures on these panels: the drawing stays, in the colours of the theme */
    public int panel(int argb, int which) {
        double[] c = lab(argb & 0xffffff), o = lab(which), p = panel(which); double d = c[0] - o[0];
        if (which == GREEN) return argb & 0xff000000 | rgb(p[0] + d * .75, p[1] * (1 - Math.abs(d)), p[2] * (1 - Math.abs(d))) & 0xffffff;
        double k = Math.min(1, Math.hypot(d, Math.hypot(c[1] - o[1], c[2] - o[2])) * 3.2); return argb & 0xff000000 | rgb(mix(p[0], accent[0], k * .42), mix(p[1], accent[1], k * .62), mix(p[2], accent[2], k * .62)) & 0xffffff;
    }

    int calc(int rgb, int mode) {
        if ((rgb == GREEN || rgb == SKY) && (mode & ~AREA) == INV) { double[] p = panel(rgb); return rgb(p[0], p[1], p[2]); }
        if (rgb == FOCUS && (mode & ~AREA) == INV) return rgb(accent[0], accent[1], accent[2]);
        if (rgb == CHART_BLUE && mode == INV && !dark) return 0x5B8FBF;
        if ((mode & WAVE) != 0 && (rgb & 0xff00ff) == 0 && rgb != 0) { double k = .10 + .90 * (rgb >> 8) / 255; int o = rgb(accent[0], accent[1], accent[2]); return (int) ((o >> 16 & 255) * k) << 16 | (int) ((o >> 8 & 255) * k) << 8 | (int) ((o & 255) * k); }
        double[] c = lab(rgb); double L = c[0], C = Math.hypot(c[1], c[2]), hue = Math.toDegrees(Math.atan2(c[2], c[1])), a, b, l;
        double strong = ss(.07, .14, C), blue = (1 - ss(28, 48, Math.abs(((hue + 98 + 540) % 360) - 180))) * ss(.012, .035, C); // hue of the original blue is about -98
        double pale = (mode & 3) == INV ? ss(.78, .85, L) * (1 - ss(.132, .152, C)) : 0; strong *= 1 - pale; // pale coloured areas (hint bars, marked fields) are backgrounds, not signal colours
        double fillA = (mode & AREA) != 0 ? ss(.68, .78, L) : 0, clay = (mode & AREA) != 0 ? ss(.03, .08, C) * (1 - ss(28, 42, Math.abs(hue - 130))) : 0; strong *= 1 - fillA;
        double pic = (mode & 2) != 0 ? ss(.10, .14, C) : 0; double[] link = {mix(this.link[0], accent[0], pic), mix(this.link[1], accent[1], pic), mix(this.link[2], accent[2], pic)};
        double calm = C > .15 ? (.15 + (C - .15) * .25) / C : L > .9 ? .6 : 1; // no glaring colours
        if ((mode & 1) == KEEP) {
            double k = L < .62 ? mix(bgDark()[0] * .82, .39, L / .62) : mix(.39, 1, (L - .62) / .38); l = mix(k, Math.max(L, .5), strong); double t = 1 - ss(.02, .06, C); double[] d = bgDark();
            return rgb(l, c[1] + d[1] * t * (1 - L), c[2] + d[2] * t * (1 - L));
        }
        double n = mix(fg[0], bg[0], dark ? Math.pow(L, 1.22) : L); // neutral ramp
        double s = dark ? Math.max(.66, Math.min(.84, L)) : Math.max(.36, Math.min(.68, L)); l = mix(n, s, strong) + (dark && (mode & AREA) == 0 ? .09 * pale * ss(.06, .11, C) : 0);
        double cool = (1 - ss(.025, .045, C)) * (1 - ss(60, 85, Math.abs((hue + 140 + 540) % 360 - 180))); // bluish greys (cards, lines) -> the warm greys of the theme
        double tint = Math.max(cool, 1 - ss(.01, .05, C)), own = .92 * calm * (1 - cool); a = c[1] * own + mix(fg[1], bg[1], L) * tint; b = c[2] * own + mix(fg[2], bg[2], L) * tint;
        if (clay > 0) { double k = Math.min(1, C / .15) * (1 - (dark ? .4 : .62) * fillA); a = mix(a, accent[1] * k, clay); b = mix(b, accent[2] * k * (1 + .35 * fillA), clay); }
        if (blue > 0) {
            double fill = ss(.76, .86, L), navy = (1 - ss(.40, .52, L)) * (1 - fill), lk = 1 - fill - navy; double fc = Math.min(1.15, C / .16 * (dark ? 1.15 : 1.1));
            double ba = accent[1] * fc * fill + icon[1] * navy + link[1] * lk, bb = accent[2] * fc * fill + icon[2] * navy + link[2] * lk;
            double bl = (n + (dark ? .035 : -.01)) * fill + icon[0] * navy + link[0] * lk; a = mix(a, ba, blue); b = mix(b, bb, blue); l = mix(l, bl, blue * Math.max(ss(.03, .08, C), fill));
        }
        return rgb(l, a, b);
    }
    double[] bgDark() { return dark ? bg : fg; }

    // ---- sRGB <-> OKLab
    static double lin(double v) { v /= 255; return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }
    static double gam(double v) { return v <= .0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1 / 2.4) - .055; }
    static double[] lab(int p) {
        double r = lin(p >> 16 & 255), g = lin(p >> 8 & 255), b = lin(p & 255); double l = Math.cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b), m = Math.cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b), s = Math.cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b);
        return new double[]{.2104542553 * l + .7936177850 * m - .0040720468 * s, 1.9779984951 * l - 2.4285922050 * m + .4505937099 * s, .0259040371 * l + .7827717662 * m - .8086757660 * s};
    }
    static int rgb(double L, double a, double b) {
        L = Math.max(0, Math.min(1, L));
        for (double k = 1; ; k -= .08) {
            double x = a * k, y = b * k, l = L + .3963377774 * x + .2158037573 * y, m = L - .1055613458 * x - .0638541728 * y, s = L - .0894841775 * x - 1.2914855480 * y; l = l * l * l; m = m * m * m; s = s * s * s;
            double r = 4.0767416621 * l - 3.3077115913 * m + .2309699292 * s, g = -1.2684380046 * l + 2.6097574011 * m - .3413193965 * s, u = -.0041960863 * l - .7034186147 * m + 1.7076147010 * s;
            if (k <= .04 || r > -.002 && g > -.002 && u > -.002 && r < 1.002 && g < 1.002 && u < 1.002) return b8(r) << 16 | b8(g) << 8 | b8(u);
        }
    }
    static int b8(double v) { return (int) Math.round(255 * gam(Math.max(0, Math.min(1, v)))); }
}
