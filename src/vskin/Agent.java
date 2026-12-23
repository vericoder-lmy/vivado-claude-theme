package vskin;

import java.io.File;
import java.lang.instrument.Instrumentation;
import java.util.jar.JarFile;

/** The launcher loads this jar into the running vivado.exe (argument: theme|language|folder of the skin). Nothing on the disk of Vivado is touched. */
public final class Agent {
    public static void agentmain(String a, Instrumentation in) {
        try {
            if (System.getProperty("vskin.on") == null) {
                // the drawing code of the Java runtime can only call classes of the boot loader: from here on everything (Core, Hook ...) comes from there
                in.appendToBootstrapClassLoaderSearch(new JarFile(new File(Agent.class.getProtectionDomain().getCodeSource().getLocation().toURI())));
                System.setProperty("vskin.on", Core.weave(a, in));
            } else System.setProperty("vskin.on", Core.set(a));
        } catch (Throwable t) { // Vivado keeps its normal look
            java.io.StringWriter w = new java.io.StringWriter(); t.printStackTrace(new java.io.PrintWriter(w)); System.setProperty("vskin.error", w.toString());
        }
    }
}