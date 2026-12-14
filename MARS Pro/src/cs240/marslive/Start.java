package cs240.marslive;

import java.awt.GraphicsEnvironment;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import mars.MarsLaunch;
import mars.tools.CS240LiveDiagnostics;

/** Entry point when the user double-clicks the extension. */
public final class Start {
    public static void main(String[] args) {
        try {
            Class.forName("Mars", false, Start.class.getClassLoader());
            // MARS 4.5 queues construction of its main window before this returns.
            Typing.installDispatcher();
            new MarsLaunch(new String[0]);
            SwingUtilities.invokeLater(CS240LiveDiagnostics::enable);
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
            String message = "Place your original Mars4_5.jar alongside MARS-Pro.jar, then open Launch-MARS-Pro.cmd.";
            System.err.println(message);
            if (!GraphicsEnvironment.isHeadless()) JOptionPane.showMessageDialog(null, message);
            System.exit(1);
        }
    }
}
