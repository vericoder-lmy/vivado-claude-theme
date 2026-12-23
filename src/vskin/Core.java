package vskin;

import java.awt.Window;
import java.io.File;
import java.lang.instrument.Instrumentation;
import vskin.boot.Hook;

/** Switches the skin on and changes the theme of the running Vivado. */
public final class Core {
    public static String weave(String a, Instrumentation in) throws Exception {
        String r = set(a); Weave.texts = a.contains("|zh|"); Weave.open(in, Weave.class.getModule()); Weave.install(in); repaint(); return r + ", " + Weave.HIT.size() + " of " + Weave.expected() + " places active now, the others as soon as Vivado loads them";
    }
    public static String set(String a) { String[] q = a.split("\\|"); String r = set(q[0], q.length > 2 && q[1].equals("zh") ? new File(q[2], "zh_CN.txt") : null); repaint(); return r; }

    /** theme id (or "original") and dictionary (or null = English) */
    public static String set(String id, File dict) {
        Tone t = Tone.ALL.get(id); Zh zh = null; try { if (dict != null && dict.exists()) zh = new Zh(dict); } catch (Exception e) { System.err.println("vivado-skin: " + e); }
        Hook.M = t == null && zh == null ? null : new Skin(t, zh); return id + (zh == null ? "" : ", " + zh.size() + " Chinese texts");
    }
    static void repaint() { java.awt.EventQueue.invokeLater(() -> { for (Window w : Window.getWindows()) if (w.isShowing()) { w.revalidate(); w.repaint(); } }); }
}