package vskin;

import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.*;
import javax.swing.*;

/** Chinese texts at the moment of drawing. Vivado itself keeps its English texts, so scripts, menus commands and logs are not affected.
    Dictionary: zh_CN.txt, one "English = Chinese" per line; "~regular expression = Chinese with $1"; "#" comment. */
final class Zh {
    private final Map<String, String> dict = new HashMap<>(); private final List<Object[]> rules = new ArrayList<>();
    private final Map<String, String> cache = new ConcurrentHashMap<>(); static final String NONE = "\0";
    /** texts without translation (only collected while developing) */
    static volatile Map<String, String> MISS;
    int size() { return dict.size() + rules.size(); }

    Zh(File f) throws java.io.IOException {
        for (String s : new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).replace("\uFEFF", "").split("\r?\n")) {
            if (s.isEmpty() || s.startsWith("#")) continue; int i = s.indexOf(" = "); if (i < 1) continue; String a = s.substring(0, i).trim(), b = s.substring(i + 3).trim(); if (b.isEmpty()) continue;
            if (a.startsWith("~")) try { rules.add(new Object[]{Pattern.compile(a.substring(1)), b}); } catch (PatternSyntaxException e) { System.err.println("vivado-skin: zh_CN.txt: " + a); }
            else dict.put(a, b);
        }
    }

    static boolean cjk(String s) { for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= 0x2E80) return true; return false; }
    /** code, console and logs use fixed width fonts: never touch them */
    static boolean mono(Font f) { if (f == null) return true; String n = f.getName().toLowerCase(); return n.contains("courier") || n.contains("consol") || n.contains("mono") || n.contains("code") || n.contains("terminal") || n.contains("cascadia") || n.contains("nsimsun") || n.contains("新宋体"); }

    String get(String s) {
        int n = s.length(); if (n < 2 || n > 400) return s; String r = cache.get(s); if (r != null) return r == NONE ? s : r;
        r = find(s); if (cache.size() > 20000) cache.clear(); cache.put(s, r == null ? NONE : r);
        if (r == null && MISS != null) { boolean l = false; for (int i = 0; i < n && !l; i++) l = Character.isLetter(s.charAt(i)) && s.charAt(i) < 128; if (l) MISS.putIfAbsent(s, Skin.where()); }
        return r == null ? s : r;
    }

    private String find(String s) {
        if (cjk(s)) return null; int a = 0, b = s.length(); while (a < b && s.charAt(a) <= ' ') a++; while (b > a && s.charAt(b - 1) <= ' ') b--; if (a == b) return null; String t = s.substring(a, b), r = dict.get(t);
        if (r == null) for (String e : new String[]{"...", ":", " *", "*"}) if (t.endsWith(e) && (r = dict.get(t.substring(0, t.length() - e.length()).trim())) != null) { r += e.equals(":") ? "：" : e; break; }
        if (r == null) for (Object[] q : rules) { Matcher m = ((Pattern) q[0]).matcher(t); if (m.matches()) { r = m.replaceAll((String) q[1]); for (int i = 1; i <= m.groupCount(); i++) if (m.group(i) != null && ((String) q[1]).contains("$" + i)) { String x = dict.get(m.group(i)); if (x != null) r = r.replace(m.group(i), x); } break; } }
        return r == null ? null : s.substring(0, a) + r + s.substring(b);
    }

    String label(Object c, String s) {
        if (s.startsWith("<html")) return s; String r = get(s); if (r == s || !(c instanceof JMenu || c instanceof JMenuItem || c instanceof JButton)) return r;
        int k = ((AbstractButton) c).getMnemonic(); if (k < 'A' || k > 'Z') return r; String e = r.endsWith("...") ? "..." : ""; return r.substring(0, r.length() - e.length()) + "(" + (char) k + ")" + e;
    }
    static int under(String s, int i) { if (!cjk(s)) return i; int k = s.lastIndexOf('('); return k >= 0 && k + 2 < s.length() && s.charAt(k + 2) == ')' ? k + 1 : -1; }
}
