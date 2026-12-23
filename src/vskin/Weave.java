package vskin;

import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.*;
import java.util.function.Consumer;
import jdk.internal.org.objectweb.asm.*;
import vskin.boot.Hook;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Adds calls of Hook to a few drawing methods of the Java runtime - in the memory of this process only, no file is changed.
    The table RULES is everything that is touched. */
public final class Weave implements ClassFileTransformer {
    static final String H = "vskin/boot/Hook", G = "sun/java2d/SunGraphics2D", STR = "Ljava/lang/String;", OBJ = "Ljava/lang/Object;";

    static final class Rule {
        final String cls, method, desc; final Consumer<MethodVisitor> start, end;
        Rule(String cls, String method, String desc, Consumer<MethodVisitor> start, Consumer<MethodVisitor> end) { this.cls = cls; this.method = method; this.desc = desc; this.start = start; this.end = end; }
    }
    /** argument n = Hook.name(argument n) */
    static Consumer<MethodVisitor> arg(int n, String name, String type, String cast) { return v -> { v.visitVarInsn(ALOAD, n); call(v, name, "(L" + type + ";)L" + type + ";"); if (cast != null) v.visitTypeInsn(CHECKCAST, cast); v.visitVarInsn(ASTORE, n); }; }
    /** argument 1 = Hook.name(this, argument 1) */
    static Consumer<MethodVisitor> own(String name, String type, String cast) { return v -> { v.visitVarInsn(ALOAD, 0); v.visitVarInsn(ALOAD, 1); call(v, name, "(" + OBJ + "L" + type + ";)L" + type + ";"); if (cast != null) v.visitTypeInsn(CHECKCAST, cast); v.visitVarInsn(ASTORE, 1); }; }
    static void call(MethodVisitor v, String name, String desc) { v.visitMethodInsn(INVOKESTATIC, H, name, desc, false); }
    static Consumer<MethodVisitor> me(String name) { return v -> { v.visitVarInsn(ALOAD, 0); call(v, name, "(" + OBJ + ")V"); }; }
    static Consumer<MethodVisitor> textOfThis(String name) { return v -> { v.visitVarInsn(ALOAD, 0); v.visitVarInsn(ALOAD, 1); call(v, name, "(" + OBJ + STR + ")" + STR); v.visitVarInsn(ASTORE, 1); }; }

    static final Rule[] RULES = {
        // colours and pictures
        new Rule(G, "setColor", "", own("color", "java/awt/Color", null), null),
        new Rule(G, "setBackground", "", own("color", "java/awt/Color", null), null),
        new Rule(G, "setPaint", "", own("paint", "java/awt/Paint", null), null),
        new Rule(G, "drawImage", "(Ljava/awt/Image;", own("image", "java/awt/Image", null), null),
        new Rule(G, "drawImage", "(Ljava/awt/image/BufferedImage;", own("image", "java/awt/Image", "java/awt/image/BufferedImage"), null),
        new Rule(G, "fillRect", "", v -> { v.visitVarInsn(ALOAD, 0); v.visitVarInsn(ILOAD, 3); v.visitVarInsn(ILOAD, 4); call(v, "fill", "(" + OBJ + "II)V"); }, null),
        new Rule(G, "<init>", "", null, v -> { v.visitVarInsn(ALOAD, 1); v.visitMethodInsn(INVOKEVIRTUAL, "sun/java2d/SurfaceData", "getDestination", "()" + OBJ, false); call(v, "target", "(" + OBJ + ")V"); }),
        new Rule("sun/awt/image/SunVolatileImage", "getBackupImage", "", null, v -> { v.visitInsn(DUP); call(v, "screen", "(" + OBJ + ")V"); }),
        // who is drawing
        new Rule("javax/swing/JComponent", "paint", "(Ljava/awt/Graphics;)V", me("enter"), me("leave")),
        // fonts (drawing and measuring must agree)
        new Rule(G, "setFont", "", arg(1, "font", "java/awt/Font", null), null),
        new Rule(G, "getFontMetrics", "(Ljava/awt/Font;", arg(1, "font", "java/awt/Font", null), null),
        new Rule("sun/font/FontDesignMetrics", "getMetrics", "(Ljava/awt/Font;", arg(0, "font", "java/awt/Font", null), null),
        // texts
        new Rule(G, "drawString", "(" + STR, textOfThis("draw"), me("drawn")),
        new Rule("sun/font/FontDesignMetrics", "stringWidth", "(" + STR, textOfThis("measure"), null),
        new Rule("javax/swing/SwingUtilities", "layoutCompoundLabelImpl", "", v -> { v.visitVarInsn(ALOAD, 0); v.visitVarInsn(ALOAD, 1); v.visitVarInsn(ALOAD, 2); call(v, "label", "(" + OBJ + OBJ + STR + ")" + STR); v.visitVarInsn(ASTORE, 2); }, null),
        new Rule("sun/swing/SwingUtilities2", "drawStringUnderlineCharAt", "", v -> { v.visitVarInsn(ALOAD, 2); v.visitVarInsn(ILOAD, 3); call(v, "under", "(" + STR + "I)I"); v.visitVarInsn(ISTORE, 3); }, null),
        new Rule("sun/awt/windows/WWindowPeer", "setTitle", "(" + STR, arg(1, "title", "java/lang/String", null), null),
    };
    /** the rules from here on are only for a translated interface (switched off: fewer changes, English stays English) */
    static final int TEXTS = 12; static boolean texts = true;
    static int expected() { return texts ? RULES.length : TEXTS; }
    static final Set<String> CLASSES = new HashSet<>();
    /** which rules found their method (shown by the self test) */
    public static final Set<Integer> HIT = Collections.synchronizedSet(new TreeSet<>());

    public static void install(Instrumentation in) throws Exception {
        for (int i = 0; i < expected(); i++) CLASSES.add(RULES[i].cls);
        in.addTransformer(new Weave(), true); List<Class<?>> l = new ArrayList<>();
        for (Class<?> c : in.getAllLoadedClasses()) if (CLASSES.contains(c.getName().replace('.', '/'))) l.add(c);
        for (Class<?> c : l) try { in.retransformClasses(c); } catch (Throwable t) { System.err.println("vivado-skin: " + c.getName() + " " + t); }
    }

    /** the runtime is made of modules: allow the drawing module to call Hook, and us to use the class file library */
    public static void open(Instrumentation in, Module me) {
        Module desk = ModuleLayer.boot().findModule("java.desktop").get(), base = Object.class.getModule();
        in.redefineModule(desk, Set.of(Hook.class.getModule()), Map.of(), Map.of(), Set.of(), Map.of());
        in.redefineModule(base, Set.of(), Map.of("jdk.internal.org.objectweb.asm", Set.of(me)), Map.of(), Set.of(), Map.of());
        in.redefineModule(desk, Set.of(), Map.of("sun.font", Set.of(me), "sun.java2d", Set.of(me), "sun.awt.image", Set.of(me)), Map.of(), Set.of(), Map.of());
    }

    @Override public byte[] transform(ClassLoader l, String n, Class<?> k, ProtectionDomain d, byte[] b) {
        if (n == null || !CLASSES.contains(n)) return null;
        try {
            ClassReader r = new ClassReader(b); ClassWriter w = new ClassWriter(r, ClassWriter.COMPUTE_MAXS);
            r.accept(new ClassVisitor(ASM6, w) {
                @Override public MethodVisitor visitMethod(int a, String m, String ds, String s, String[] e) {
                    MethodVisitor v = super.visitMethod(a, m, ds, s, e); if (v == null || (a & (ACC_ABSTRACT | ACC_NATIVE)) != 0) return v;
                    for (int i = 0; i < expected(); i++) { Rule q = RULES[i]; if (q.cls.equals(n) && q.method.equals(m) && ds.startsWith(q.desc)) { HIT.add(i); return new Edit(v, q); } }
                    return v;
                }
            }, 0);
            return w.toByteArray();
        } catch (Throwable t) { System.err.println("vivado-skin: " + n + " " + t); return null; }
    }

    static final class Edit extends MethodVisitor {
        final Rule q;
        Edit(MethodVisitor v, Rule q) { super(ASM6, v); this.q = q; }
        @Override public void visitCode() { super.visitCode(); if (q.start != null) q.start.accept(mv); }
        @Override public void visitInsn(int o) { if (q.end != null && (o >= IRETURN && o <= RETURN || o == ATHROW && q.start != null)) q.end.accept(mv); super.visitInsn(o); }
    }
}
