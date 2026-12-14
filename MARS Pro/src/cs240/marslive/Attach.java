package cs240.marslive;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import javax.swing.*;
import mars.Globals;
import mars.venus.EditPane;
import mars.venus.editors.MARSTextEditingArea;

/** Adds diagnostics to stock MARS 4.5 editor panes using their Swing components. */
public final class Attach {
    private static final String INSTALLED = "cs240.marslive.attached";

    private Attach() {}

    public static void enable(JTabbedPane tabs) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> enable(tabs));
            return;
        }
        if (tabs.getClientProperty(INSTALLED) == null) {
            tabs.putClientProperty(INSTALLED, Boolean.TRUE);
            tabs.addChangeListener(e -> attachSelected(tabs));
            tabs.addPropertyChangeListener("indexForTitle", e -> refreshSelected(tabs));
            Globals.getSettings().addObserver((settings, arg) -> SwingUtilities.invokeLater(() -> refreshSelected(tabs)));
        }
        attachSelected(tabs);
    }

    static void refreshSelected(JTabbedPane tabs) {
        Component selected = tabs.getSelectedComponent();
        if (selected instanceof EditPane) {
            LiveDiagnostics footer = (LiveDiagnostics)((EditPane)selected).getClientProperty(INSTALLED);
            if (footer != null) footer.refresh();
        }
    }

    private static void attachSelected(JTabbedPane tabs) {
        Component selected = tabs.getSelectedComponent();
        if (!(selected instanceof EditPane)) return;
        EditPane pane = (EditPane)selected;
        if (pane.getClientProperty(INSTALLED) != null) return;
        MARSTextEditingArea editor = findEditor(pane);
        BorderLayout layout = (BorderLayout)pane.getLayout();
        JPanel info = (JPanel)layout.getLayoutComponent(BorderLayout.SOUTH);
        if (editor == null || info == null) throw new IllegalStateException("Unsupported MARS editor layout");
        pane.remove(info);
        LiveDiagnostics footer = new LiveDiagnostics(tabs, pane, editor, info);
        pane.putClientProperty(INSTALLED, footer);
        pane.add(footer, BorderLayout.SOUTH);
        pane.revalidate();
        pane.repaint();
        footer.refresh();
    }

    static MARSTextEditingArea findEditor(Component component) {
        if (component instanceof MARSTextEditingArea) return (MARSTextEditingArea)component;
        if (component instanceof Container) {
            for (Component child : ((Container)component).getComponents()) {
                MARSTextEditingArea editor = findEditor(child);
                if (editor != null) return editor;
            }
        }
        return null;
    }
}
