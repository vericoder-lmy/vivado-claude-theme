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
    static double light(int p) { return (.30 * (p >> 16 & 255) + .59 * (p >> 8 & 255) + .11 * (p & 255)) / 255; }
    static boolean keep(Component c) { if (DARK.containsKey(c)) return true; if (!c.isBackgroundSet() || !c.isOpaque()) return false; Color b = c.getBackground(); return b != null && light(b.getRGB()) < .47; }

    /** light parts inside a dark view (heads of the lists, dividers, scroll bars) belong to the interface again */
    static final ClassValue<Boolean> PART = new ClassValue<>() { @Override protected Boolean computeValue(Class<?> k) { for (Class<?> x = k; x != null; x = x.getSuperclass()) if (x.getName().matches("javax\\.swing\\.JScrollBar|javax\\.swing\\.table\\.JTableHeader|com\\.jidesoft\\.swing\\.JideSplitPaneDivider|org\\.jdesktop\\.swingx\\.JXPanel")) return true; return false; } };
    static boolean lit(Component c) { if (PART.get(c.getClass())) return !c.isBackgroundSet() || light(c.getBackground().getRGB()) > .8; return c.isOpaque() && c.isBackgroundSet() && light(c.getBackground().getRGB()) > .85; }

    /** a large dark area under everything else: device view, waveform ... keep it dark, also the next time */
    @Override public void fill(Object g, int w, int h) {
        State s = S.get(); if (t == null || s.mode == Tone.KEEP || s.depth == 0 || memory(g)) return; Graphics2D q = (Graphics2D) g; Color c = q.getColor(); if (!(c instanceof Done) || c.getAlpha() < 200) return; int raw = ((Done) c).raw; if (light(raw) > .30) return;
        Component p = s.who[s.depth - 1]; if (p == null || w * (double) h < .55 * p.getWidth() * p.getHeight() || p.getHeight() < 60) return;
        DARK.put(p, true); s.mode = Tone.KEEP; q.setColor(new Color(raw, true));
    }

    @Override public void enter(Object o) {
        State s = S.get(); Component c = (Component) o;
        if (s.depth == 0 || c instanceof javax.swing.JRootPane || s.depth >= 255) { s.depth = 0; s.who[0] = c; s.mode = Tone.INV; for (Component p = c; p != null; p = p.getParent()) { if (keep(p)) { s.mode = Tone.KEEP; break; } if (lit(p)) break; } s.old[0] = Tone.INV; s.depth = 1; return; }
        s.who[s.depth] = c; s.old[s.depth++] = s.mode; if (keep(c)) s.mode = Tone.KEEP; else if (s.mode == Tone.KEEP && lit(c)) s.mode = Tone.INV;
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
    Color color(Color c) { if (t == null || c instanceof Done) return c; return new Done(t.map(c.getRGB(), mode()), c.getRGB()); }
    static final ClassValue<Boolean> WAVES = new ClassValue<>() { @Override protected Boolean computeValue(Class<?> k) { return k.getName().contains(".waveform."); } };
    static int mode() { State s = S.get(); return s.mode == Tone.KEEP && wave(s) ? Tone.KEEP + Tone.WAVE : s.mode; }
    static boolean wave(State s) { Component c = s.depth > 0 ? s.who[s.depth - 1] : null; for (int n = 0; c != null && n < 3; n++, c = c.getParent()) if (WAVES.get(c.getClass())) return true; return false; }
    Color[] colors(Color[] c) { Color[] r = new Color[c.length]; for (int i = 0; i < r.length; i++) r[i] = color(c[i]); return r; }
    @Override public Paint paint(Object g0, Paint p) {
        if (p instanceof Color) return color(g0, (Color) p); if (t == null || memory(g0)) return p;
        if (p instanceof GradientPaint) { GradientPaint g = (GradientPaint) p; return new GradientPaint(g.getPoint1(), color(g.getColor1()), g.getPoint2(), color(g.getColor2()), g.isCyclic()); }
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
        int m = S.get().mode; if (m == Tone.INV && i instanceof BufferedImage && i.getWidth(null) > 200 && i.getHeight(null) > 80 && dark((BufferedImage) i)) m = Tone.KEEP; boolean wave = m == Tone.KEEP && i.getWidth(null) > 60 && wave(S.get()); int k = wave ? 2 : m; if (wave) m += Tone.WAVE; SoftReference<Image> r = cache[k].get(i); Image x = r == null ? null : r.get(); if (x != null) return x;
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

    BufferedImage convert(Image i, int mode) {
        if (i instanceof Ready) return (Ready) i;
        if (!(i instanceof BufferedImage)) new javax.swing.ImageIcon(i); // waits until it is loaded
        int w = i.getWidth(null), h = i.getHeight(null); if (w <= 0 || h <= 0) return null; int[] p = new int[w * h];
        if (i instanceof BufferedImage) ((BufferedImage) i).getRGB(0, 0, w, h, p, 0, w);
        else try { PixelGrabber g = new PixelGrabber(i, 0, 0, w, h, p, 0, w); if (!g.grabPixels(3000)) return null; } catch (InterruptedException e) { return null; }
        int side = mode == Tone.INV ? panel(i) : 0; boolean panel = side != 0;
        for (int k = 0; k < p.length; k++) if (p[k] >>> 24 != 0) p[k] = panel ? t.panel(p[k], side) : t.map(p[k], mode + 2);
        Ready o = new Ready(w, h); o.setRGB(0, 0, w, h, p, 0, w); return o;
    }
}
