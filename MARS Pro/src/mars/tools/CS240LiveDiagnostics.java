package mars.tools;

import cs240.marslive.Attach;
import cs240.marslive.ProMenus;
import javax.swing.JTabbedPane;
import mars.Globals;

/** Public MARS Tools entry point for users launching both JARs on the classpath. */
public final class CS240LiveDiagnostics implements MarsTool {
    public String getName() { return "MARS Pro Guide"; }
    public void action() {
        enable();
        ProMenus.showHelp(Globals.getGui());
    }
    public static void enable() {
        ProMenus.install(Globals.getGui());
        Attach.enable((JTabbedPane)Globals.getGui().getMainPane().getEditTabbedPane());
    }
}
