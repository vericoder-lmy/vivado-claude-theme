package vskin;

import com.sun.tools.attach.VirtualMachine;
import java.io.File;

/** Started by the launcher: loads this jar into the running Vivado.  java -cp vivado-skin.jar vskin.Attach (process number) (theme|language|folder) */
public final class Attach {
    public static void main(String[] a) throws Exception {
        String jar = new File(Attach.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getAbsolutePath(); VirtualMachine v = VirtualMachine.attach(a[0]);
        try { v.loadAgent(jar, a[1]); java.util.Properties p = v.getSystemProperties(); String r = p.getProperty("vskin.on"), e = p.getProperty("vskin.error"); System.out.println(r != null ? "ok " + r : "error " + e); } finally { v.detach(); }
    }
}
