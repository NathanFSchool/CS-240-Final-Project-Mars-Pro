package cs240.marslive;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.function.BooleanSupplier;
import javax.swing.*;
import mars.venus.*;

/** Exposes the extension through the same menus and actions as stock MARS. */
public final class ProMenus {
    private ProMenus() {}

    public static void install(VenusUI frame) {
        JMenuBar bar=frame.getJMenuBar();
        if (bar.getClientProperty("marspro.menus")!=null) return;
        bar.putClientProperty("marspro.menus",Boolean.TRUE);
        String originalTitle=frame.getTitle();
        frame.addPropertyChangeListener("title", e -> {
            String title=(String)e.getNewValue();
            if (title!=null && title.endsWith(originalTitle))
                frame.setTitle(title.substring(0,title.length()-originalTitle.length())+"MARS Pro");
        });
        frame.setTitle("MARS Pro");
        JMenu run=menu(bar,"Run"), settings=menu(bar,"Settings"), help=menu(bar,"Help");
        EditTabbedPane tabs=(EditTabbedPane)frame.getMainPane().getEditTabbedPane();
        Action assemble=frame.getRunAssembleAction();
        Action go=null;
        for (Component item:run.getMenuComponents())
            if (item instanceof JMenuItem && ((JMenuItem)item).getAction() instanceof RunGoAction)
                go=((JMenuItem)item).getAction();
        if (go==null) throw new IllegalStateException("Missing MARS Run action");
        final Action start=go;
        Action both=new AbstractAction("Assemble and Run") {
            public void actionPerformed(ActionEvent e) {
                EditPane lead=tabs.getCurrentEditTab();
                if (lead==null) return;
                // Save the active document first, including Save As for a new file.
                if ((lead.isNew() || lead.hasUnsavedEdits()) && !tabs.saveCurrentFile()) return;
                boolean otherDirty=false;
                for (int i=0;i<tabs.getTabCount();i++) {
                    EditPane pane=(EditPane)tabs.getComponentAt(i);
                    if (!pane.isNew() && pane.hasUnsavedEdits()) otherDirty=true;
                }
                if (otherDirty) {
                    int answer=JOptionPane.showConfirmDialog(frame,
                        "Other open files have unsaved changes. Save all named files before running?",
                        "Assemble and Run",JOptionPane.OK_CANCEL_OPTION);
                    if (answer!=JOptionPane.OK_OPTION) return;
                    try {
                        for (int i=0;i<tabs.getTabCount();i++) {
                            EditPane pane=(EditPane)tabs.getComponentAt(i);
                            if (pane.isNew() || !pane.hasUnsavedEdits()) continue;
                            tabs.setSelectedComponent(pane);
                            if (!tabs.saveCurrentFile()) return;
                        }
                    } finally { tabs.setSelectedComponent(lead); }
                }
                if (assemble.isEnabled()) assembleAndRun(assemble,start,e,
                    () -> FileStatus.isAssembled() && FileStatus.get()==FileStatus.RUNNABLE);
            }
        };
        both.putValue(Action.SHORT_DESCRIPTION,"Save, assemble and run the active program");
        Runnable update=() -> {
            EditPane pane=tabs.getCurrentEditTab();
            both.setEnabled(assemble.isEnabled() || (pane!=null && pane.isNew() && FileStatus.get()!=FileStatus.RUNNING));
        };
        assemble.addPropertyChangeListener(e -> update.run());
        tabs.addChangeListener(e -> SwingUtilities.invokeLater(update));
        update.run();
        run.addSeparator(); run.add(both);
        JToolBar toolbar=findToolbar(frame.getContentPane());
        if (toolbar!=null) { toolbar.addSeparator(); toolbar.add(both); toolbar.revalidate(); }
        JMenu options=new JMenu("MARS Pro");
        JCheckBoxMenuItem live=new JCheckBoxMenuItem("Live error checking",true);
        live.addActionListener(e -> { LiveDiagnostics.enabled=live.isSelected(); Attach.refreshSelected(tabs); });
        JCheckBoxMenuItem auto=new JCheckBoxMenuItem("Autocorrect while typing",true);
        auto.addActionListener(e -> Typing.autocorrect=auto.isSelected());
        options.add(live); options.add(auto); settings.add(options);
        JMenuItem guide=new JMenuItem("MARS Pro Guide");
        guide.addActionListener(e -> showHelp(frame)); help.insert(guide,0);
    }

    static void assembleAndRun(Action assemble, Action go, ActionEvent e, BooleanSupplier succeeded) {
        assemble.actionPerformed(e);
        if (succeeded.getAsBoolean() && go.isEnabled()) go.actionPerformed(e);
    }

    private static JMenu menu(JMenuBar bar,String title) {
        for (int i=0;i<bar.getMenuCount();i++) if (title.equals(bar.getMenu(i).getText())) return bar.getMenu(i);
        throw new IllegalStateException("Missing MARS "+title+" menu");
    }

    private static JToolBar findToolbar(Container root) {
        for (Component child:root.getComponents()) {
            if (child instanceof JToolBar) return (JToolBar)child;
            if (child instanceof Container) {
                JToolBar bar=findToolbar((Container)child);
                if (bar!=null) return bar;
            }
        }
        return null;
    }

    public static void showHelp(JFrame parent) {
        try {
            JEditorPane help=new JEditorPane(ProMenus.class.getResource("/guide.html"));
            help.setEditable(false); help.setCaretPosition(0);
            JScrollPane scroll=new JScrollPane(help); scroll.setPreferredSize(new Dimension(620,440));
            JOptionPane.showMessageDialog(parent,scroll,"MARS Pro Guide",JOptionPane.PLAIN_MESSAGE);
        } catch(IOException e) { JOptionPane.showMessageDialog(parent,"Open README.txt for the project guide."); }
    }
}
