package vskin;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.*;
import java.lang.ref.SoftReference;
import java.util.*;
import java.util.List;
import vskin.boot.Hook;

/** The mapper behind Hook: colours, gradients and pictures of the interface in the colours of the theme. */
public final class Skin implements Hook.Mapper {
    final Tone t; final Zh zh;
    Skin(Tone t, Zh zh) { this.t = t; this.zh = zh; }

    /** Colours are converted exactly once, when something reaches the screen. Pictures in memory keep the original colours and are converted when they are shown. */
    static boolean memory(Object g) { sun.java2d.SurfaceData d = ((sun.java2d.SunGraphics2D) g).surfaceData; return d instanceof sun.awt.image.BufImgSurfaceData && !Hook.SCREEN.containsKey(d.getDestination()); }

    /** a converted colour that remembers the original, for programs that read the colour of a drawing and set it back */
    static final class Done extends Color { final int raw; Done(int argb, int raw) { super(argb, true); this.raw = raw; } }

    // ---- who is drawing: parts that are dark in the original keep dark / light the way they are
    static final class State { int mode = Tone.INV, depth; int[] old = new int[256]; Component[] who = new Component[256]; }
    static final ThreadLocal<State> S = ThreadLocal.withInitial(State::new);
    static final Map<Component, Boolean> DARK = Collections.synchronizedMap(new WeakHashMap<>()); // painted itself dark
    static final Map<Component, Boolean> CHART = Collections.synchronizedMap(new WeakHashMap<>()); static final int PLOT = 16; // light view with a dark chart inside (slack histogram, clock interaction): only the chart stays dark
    static boolean grey(int p, int from, int to) { int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255; return Math.abs(r - g) < 6 && Math.abs(g - b) < 6 && g >= from && g <= to; }
    static double light(int p) { return (.30 * (p >> 16 & 255) + .59 * (p >> 8 & 255) + .11 * (p & 255)) / 255; }
    static boolean keep(Component c) { if (DARK.containsKey(c)) return true; if (!c.isBackgroundSet() || !c.isOpaque()) return false; Color b = c.getBackground(); return b != null && light(b.getRGB()) < .47; }

    /** light parts inside a dark view (heads of the lists, dividers, scroll bars) belong to the interface again */
    static final ClassValue<Boolean> PART = new ClassValue<>() { @Override protected Boolean computeValue(Class<?> k) { for (Class<?> x = k; x != null; x = x.getSuperclass()) if (x.getName().matches("javax\\.swing\\.JScrollBar|javax\\.swing\\.table\\.JTableHeader|com\\.jidesoft\\.swing\\.JideSplitPaneDivider|org\\.jdesktop\\.swingx\\.JXPanel")) return true; return false; } };
    static boolean lit(Component c) { if (PART.get(c.getClass())) return !c.isBackgroundSet() || light(c.getBackground().getRGB()) > .8; return c.isOpaque() && c.isBackgroundSet() && light(c.getBackground().getRGB()) > .85; }

    /** a large dark area under everything else: device view, waveform ... keep it dark, also the next time */
    @Override public void fill(Object g, int w, int h) {
        State s = S.get(); if (t == null || s.depth == 0 || memory(g)) return; if (s.mode == Tone.KEEP) { ground((Graphics2D) g, s.who[s.depth - 1], w, h); return; } Graphics2D q = (Graphics2D) g; Color c = q.getColor(); if (!(c instanceof Done) || c.getAlpha() < 200) return; int raw = ((Done) c).raw; if (light(raw) > .30) return;
        Component p = s.who[s.depth - 1]; if (s.mode == PLOT && grey(raw, 0, 24) && w * h >= 40) { q.setColor(new Done(t.map(raw, Tone.KEEP), raw)); return; }
        if (p == null || w * (double) h < .55 * p.getWidth() * p.getHeight() || p.getHeight() < 60) return;
        if (lit(p) && (w < p.getWidth() - 12 || h < p.getHeight() - 12)) { CHART.put(p, true); s.mode = PLOT; q.setColor(new Done(t.map(raw, Tone.KEEP), raw)); return; }
        DARK.put(p, true); s.mode = Tone.KEEP; q.setColor(new Color(raw, true));
    }

    /** the frame of a dark view fills itself white although its background is dark (white line at the edge of the device view) */
    void ground(Graphics2D q, Component p, int w, int h) {
        if (!(p instanceof javax.swing.JViewport) || w < p.getWidth() || h < p.getHeight() || !p.isBackgroundSet() || light(p.getBackground().getRGB()) > .30) return; Color c = q.getColor();
        if (c instanceof Done && light(((Done) c).raw) > .85) { int raw = p.getBackground().getRGB(); q.setColor(new Done(t.map(raw, Tone.KEEP), raw)); }
    }

    @Override public void enter(Object o) {
        State s = S.get(); Component c = (Component) o;
        if (s.depth == 0 || c instanceof javax.swing.JRootPane || s.depth >= 255) { s.depth = 0; s.who[0] = c; s.mode = Tone.INV; for (Component p = c; p != null; p = p.getParent()) { if (keep(p)) { s.mode = Tone.KEEP; break; } if (CHART.containsKey(p)) { s.mode = PLOT; break; } if (lit(p)) break; } s.old[0] = Tone.INV; s.depth = 1; return; }
        s.who[s.depth] = c; s.old[s.depth++] = s.mode; if (keep(c)) s.mode = Tone.KEEP; else if (!CHART.isEmpty() && CHART.containsKey(c)) s.mode = PLOT; else if (s.mode != Tone.INV && lit(c)) s.mode = Tone.INV;
    }
    @Override public void leave(Object o) { State s = S.get(); if (s.depth > 0) s.mode = s.old[--s.depth]; }

    // ---- texts

    static String where() { State s = S.get(); return s.depth > 0 ? s.who[s.depth - 1].getClass().getName() : "-"; }
    @Override public String measure(Object f, String s) { return zh == null || Zh.mono(((FontMetrics) f).getFont()) ? s : zh.get(s); }
    @Override public String draw(Object g, String s) { return zh == null || Zh.mono(((Graphics2D) g).getFont()) ? s : zh.get(s); }
    @Override public void drawn(Object g) { }

    // ---- fonts: one clear font for the interface, one for code; both can show Chinese
    static String UI = "Microsoft YaHei UI", CODE = "Cascadia Mono"; static final Map<Font, Font> FONTS = new java.util.concurrent.ConcurrentHashMap<>();
    static { Set<String> l = new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ENGLISH))); if (!l.contains(CODE)) CODE = "Consolas"; if (!l.contains(UI)) UI = "Dialog"; }
    @Override public Font font(Font f) {
        Font r = FONTS.get(f); if (r != null) return r; String n = f.getName(); if (n.equals(UI) || n.equals(CODE)) return f; boolean m = Zh.mono(f);
        if (!m && !n.toLowerCase().matches("arial.*|dialog.*|tahoma|sansserif|helvetica|segoe ui|verdana|ms sans serif|microsoft yahei.*|simsun|宋体|微软雅黑.*|open sans.*|serif")) r = f;
        else { float z = f.getSize2D(); r = sun.font.FontUtilities.getCompositeFontUIResource(new Font(m ? CODE : UI, f.getStyle(), Math.round(z)).deriveFont(f.getStyle(), z)); if (f.isTransformed()) r = r.deriveFont(f.getTransform()); }
        if (FONTS.size() > 4000) FONTS.clear(); FONTS.put(f, r); return r;
    }
    @Override public String label(Object c, Object f, String s) { return zh == null || f != null && Zh.mono(((FontMetrics) f).getFont()) ? s : zh.label(c, s); }
    @Override public int under(String s, int i) { return zh == null ? i : Zh.under(s, i); }
    @Override public String title(String s) { return zh == null ? s : zh.get(s); }

    // ---- colours
    @Override public Color color(Object g, Color c) { if (memory(g)) return c instanceof Done ? new Color(((Done) c).raw, true) : c; return color(c); }
    Color color(Color c) { if (t == null || c instanceof Done) return c; int p = c.getRGB(), v = p, m = mode(); State s = S.get(); if (s.mode == PLOT) { if (grey(p, 40, 120)) m = Tone.KEEP; else if (p == 0xff00ff00) v = 0xff0ea600; else if (p == 0xff888800 && t.dark) v = 0xff000000; } else if (p == 0xff000000 && s.depth > 0 && LEGEND.get(s.who[s.depth - 1].getClass())) m = Tone.KEEP; return new Done(t.map(v, m), p); } // charts: quiet grid, calm green, clear numbers
    static final ClassValue<Boolean> WAVES = new ClassValue<>() { @Override protected Boolean computeValue(Class<?> k) { return k.getName().contains(".waveform."); } };
    static final ClassValue<Boolean> LEGEND = new ClassValue<>() { @Override protected Boolean computeValue(Class<?> k) { return k.getName().startsWith("com.jidesoft.chart.Legend$"); } }; // its black is the ground of the chart
    static int mode() { State s = S.get(); return s.mode == Tone.KEEP && wave(s) ? Tone.KEEP + Tone.WAVE : s.mode == PLOT ? Tone.INV : s.mode; }
    static boolean wave(State s) { Component c = s.depth > 0 ? s.who[s.depth - 1] : null; for (int n = 0; c != null && n < 3; n++, c = c.getParent()) if (WAVES.get(c.getClass())) return true; return false; }
    Color area(Color c) { if (c instanceof Done) return c; int m = mode(); return new Done(t.map(c.getRGB(), m == Tone.INV ? Tone.AREA : m), c.getRGB()); } // gradients always fill something
    Color[] colors(Color[] c) { Color[] r = new Color[c.length]; for (int i = 0; i < r.length; i++) r[i] = area(c[i]); return r; }
    @Override public Paint paint(Object g0, Paint p) {
        if (p instanceof Color) return color(g0, (Color) p); if (t == null || memory(g0)) return p;
        if (p instanceof GradientPaint) { GradientPaint g = (GradientPaint) p; return new GradientPaint(g.getPoint1(), area(g.getColor1()), g.getPoint2(), area(g.getColor2()), g.isCyclic()); }
        if (p instanceof LinearGradientPaint) { LinearGradientPaint g = (LinearGradientPaint) p; return new LinearGradientPaint(g.getStartPoint(), g.getEndPoint(), g.getFractions(), colors(g.getColors()), g.getCycleMethod(), g.getColorSpace(), g.getTransform()); }
        if (p instanceof RadialGradientPaint) { RadialGradientPaint g = (RadialGradientPaint) p; return new RadialGradientPaint(g.getCenterPoint(), g.getRadius(), g.getFocusPoint(), g.getFractions(), colors(g.getColors()), g.getCycleMethod(), g.getColorSpace(), g.getTransform()); }
        if (p instanceof TexturePaint) { TexturePaint g = (TexturePaint) p; return new TexturePaint((BufferedImage) image(g0, g.getImage()), g.getAnchorRect()); }
        return p;
    }

    // ---- pictures (icons, parts of the original skin)
    @SuppressWarnings("unchecked") final Map<Image, SoftReference<Image>>[] cache = new Map[]{Collections.synchronizedMap(new WeakHashMap<>()), Collections.synchronizedMap(new WeakHashMap<>()), Collections.synchronizedMap(new WeakHashMap<>())}; // INV, KEEP, waveform
    @Override public void target(Object i) { if (i instanceof BufferedImage) for (Map<Image, SoftReference<Image>> c : cache) c.remove(i); }

    @Override public Image image(Object g, Image i) {
        if (t == null || i instanceof VolatileImage || Hook.SCREEN.containsKey(i) || i instanceof Ready || i instanceof ReadySet || memory(g)) return i;
        int m = S.get().mode; if (m == PLOT) m = Tone.INV; if (m == Tone.INV && i instanceof BufferedImage && i.getWidth(null) > 200 && i.getHeight(null) > 80 && dark((BufferedImage) i)) m = Tone.KEEP; boolean wave = m == Tone.KEEP && i.getWidth(null) > 60 && wave(S.get()); int k = wave ? 2 : m; if (wave) m += Tone.WAVE; SoftReference<Image> r = cache[k].get(i); Image x = r == null ? null : r.get(); if (x != null) return x;
        if (i instanceof MultiResolutionImage) { List<Image> l = new ArrayList<>(); for (Image v : ((MultiResolutionImage) i).getResolutionVariants()) { Image c = convert(v, m); if (c == null) return i; l.add(c); } x = new ReadySet(l.toArray(new Image[0])); }
        else x = convert(i, m);
        if (x == null) return i;
        if (!(i instanceof BufferedImage) || i.getWidth(null) * i.getHeight(null) <= 40000 || panel(i) != 0) cache[k].put(i, new SoftReference<>(x)); // big pictures in memory may change later
        return x;
    }

    static final class Ready extends BufferedImage { Ready(int w, int h) { super(w, h, TYPE_INT_ARGB); } }
    static final class ReadySet extends BaseMultiResolutionImage { ReadySet(Image... l) { super(0, l); } }
    /** a large picture that is mostly dark: a view that was painted in memory */
    static boolean dark(BufferedImage b) { int n = 0, w = b.getWidth(), h = b.getHeight(); for (int k = 0; k < 64; k++) { int p = b.getRGB((int) ((k % 8 + .5) * w / 8), (int) ((k / 8 + .5) * h / 8)); if (p >>> 24 > 200 && light(p) < .30) n++; } return n > 38; }

    /** pictures of the start page: their left edge has exactly the colour of the panel */
    static int panel(Image i) { if (!(i instanceof BufferedImage) || i.getWidth(null) < 150 || i.getHeight(null) < 90) return 0; int c = ((BufferedImage) i).getRGB(0, i.getHeight(null) / 2) & 0xffffff; return c == Tone.GREEN || c == Tone.SKY ? c : 0; }

    /** a strip or tile of one colour (hint bars, title bars): an area like any other, not an icon */
    static boolean bar(int[] p, int w, int h) {
        if (w >= 7 && h >= 7 && w <= 20 && h <= 20 && p[0] >>> 24 > 200) { int c = p[h / 2 * w + w / 2]; boolean one = c >>> 24 > 200; for (int y = 2; one && y < h - 2; y++) for (int x = 2; x < w - 2; x++) if (p[y * w + x] != c) { one = false; break; } if (one) return true; } // colour of a legend: like the colour in the chart
        if (w < 16 || h < 10) return false; int c = p[h / 2 * w]; if (c >>> 24 <= 200) return false;
        for (int k = 1; k < 8; k++) if (p[h / 2 * w + k * (w - 1) / 7] != c || w < 120 && p[k * (h - 1) / 7 * w + w / 2] != c) return false; return true;
    }

    BufferedImage convert(Image i, int mode) {
        if (i instanceof Ready) return (Ready) i;
        if (!(i instanceof BufferedImage)) new javax.swing.ImageIcon(i); // waits until it is loaded
        int w = i.getWidth(null), h = i.getHeight(null); if (w <= 0 || h <= 0) return null; int[] p = new int[w * h];
        if (i instanceof BufferedImage) ((BufferedImage) i).getRGB(0, 0, w, h, p, 0, w);
        else try { PixelGrabber g = new PixelGrabber(i, 0, 0, w, h, p, 0, w); if (!g.grabPixels(3000)) return null; } catch (InterruptedException e) { return null; }
        int side = mode == Tone.INV ? panel(i) : 0; boolean panel = side != 0; int m = bar(p, w, h) ? mode : mode + 2; if (mode == Tone.INV && w >= 300 && h >= 200) m += Tone.AREA;
        for (int k = 0; k < p.length; k++) if (p[k] >>> 24 != 0) p[k] = panel ? t.panel(p[k], side) : t.map(p[k], m);
        Ready o = new Ready(w, h); o.setRGB(0, 0, w, h, p, 0, w); return o;
    }
}
