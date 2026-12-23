package vskin.boot;

import java.awt.*;

/** Called from the drawing code of the Java runtime (see Weave). Without a mapper everything is drawn as usual; an error in the skin never reaches Vivado. */
public final class Hook {
    public interface Mapper {
        Color color(Object graphics, Color c);
        Paint paint(Object graphics, Paint p);
        Image image(Object graphics, Image i);
        void target(Object image);
        void fill(Object graphics, int w, int h);
        void enter(Object component);
        void leave(Object component);
        Font font(Font f);
        String measure(Object metrics, String s);
        String draw(Object graphics, String s);
        void drawn(Object graphics);
        String label(Object component, Object metrics, String s);
        int under(String s, int index);
        String title(String s);
    }

    public static volatile Mapper M;

    /** pictures in memory that stand for the screen (without graphics acceleration Java buffers its windows this way) */
    public static final java.util.Map<Object, Boolean> SCREEN = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    public static void screen(Object i) { if (i != null) SCREEN.put(i, true); }

    public static Color color(Object g, Color c) { Mapper m = M; if (m == null || c == null) return c; try { return m.color(g, c); } catch (Throwable t) { return c; } }
    public static Paint paint(Object g, Paint p) { Mapper m = M; if (m == null || p == null) return p; try { return m.paint(g, p); } catch (Throwable t) { return p; } }
    public static Image image(Object g, Image i) { Mapper m = M; if (m == null || i == null) return i; try { return m.image(g, i); } catch (Throwable t) { return i; } }
    /** somebody starts to draw into a picture in memory: its content changes */
    public static void target(Object i) { Mapper m = M; if (m != null && i != null) try { m.target(i); } catch (Throwable t) { } }
    public static void fill(Object g, int w, int h) { Mapper m = M; if (m != null && w > 90 && h > 14) try { m.fill(g, w, h); } catch (Throwable t) { } }
    public static void enter(Object c) { Mapper m = M; if (m != null) try { m.enter(c); } catch (Throwable t) { } }
    public static void leave(Object c) { Mapper m = M; if (m != null) try { m.leave(c); } catch (Throwable t) { } }
    // ---- texts
    public static Font font(Font f) { Mapper m = M; if (m == null || f == null) return f; try { return m.font(f); } catch (Throwable t) { return f; } }
    public static String measure(Object f, String s) { Mapper m = M; if (m == null || s == null) return s; try { return m.measure(f, s); } catch (Throwable t) { return s; } }
    public static String draw(Object g, String s) { Mapper m = M; if (m == null || s == null) return s; try { return m.draw(g, s); } catch (Throwable t) { return s; } }
    public static void drawn(Object g) { Mapper m = M; if (m != null) try { m.drawn(g); } catch (Throwable t) { } }
    public static String label(Object c, Object f, String s) { Mapper m = M; if (m == null || s == null) return s; try { return m.label(c, f, s); } catch (Throwable t) { return s; } }
    public static int under(String s, int i) { Mapper m = M; if (m == null || s == null || i < 0) return i; try { return m.under(s, i); } catch (Throwable t) { return i; } }
    public static String title(String s) { Mapper m = M; if (m == null || s == null) return s; try { return m.title(s); } catch (Throwable t) { return s; } }
}
