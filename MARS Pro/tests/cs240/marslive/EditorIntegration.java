package cs240.marslive;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.swing.*;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import mars.MIPSprogram;
import java.util.ArrayList;

import mars.Globals;
import mars.Settings;
import mars.mips.hardware.MemoryConfigurations;
import mars.mips.hardware.Memory;
import mars.mips.hardware.RegisterFile;
import mars.venus.*;
import mars.venus.editors.MARSTextEditingArea;
import mars.venus.editors.generic.GenericTextArea;
import mars.venus.editors.jeditsyntax.*;

public class EditorIntegration {
    static MARSTextEditingArea editor;
    static JEditBasedTextArea syntax;
    static LiveDiagnostics footer;
    static JList<?> rows;
    static JLabel status;
    static JPanel host;
    static JTabbedPane tabs;
    static int pausedPC;
    static EditPane owner;
    static String good, bad;
    static File file;
    static int addr;
    static boolean plain;
    static KeyEventDispatcher proDispatcher;
    static class TestFocusManager extends DefaultKeyboardFocusManager {
        KeyEventDispatcher lastDispatcher() {
            java.util.List<KeyEventDispatcher> dispatchers=getKeyEventDispatchers();
            return dispatchers.get(dispatchers.size()-1);
        }
    }

    static <T> T ui(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    static <T extends Component> T find(Container parent, Class<T> type, String prefix) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child) && (prefix == null || ((JLabel) child).getText().startsWith(prefix))) {
                return type.cast(child);
            }
            if (child instanceof Container) {
                T match = find((Container) child, type, prefix);
                if (match != null) return match;
            }
        }
        return null;
    }

    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
    static void layout(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) if (child instanceof Container) layout((Container)child);
    }

    static void expect(String ending) throws Exception {
        long end = System.nanoTime() + 10_000_000_000L;
        while (System.nanoTime() < end) {
            if (ui(() -> status.getText().endsWith(ending))) return;
            Thread.sleep(30);
        }
        throw new AssertionError("Expected " + ending + ", saw " + ui(() -> status.getText() + " / " + status.getToolTipText()));
    }

    static JButton button(Container root,String label) {
        for (Component c:root.getComponents()) {
            if (c instanceof JButton && label.equals(((JButton)c).getText())) return (JButton)c;
            if (c instanceof Container) { JButton b=button((Container)c,label); if (b!=null) return b; }
        }
        return null;
    }

    static boolean key(int kind,int code,char ch) {
        java.awt.event.KeyEvent event=new java.awt.event.KeyEvent((Component)editor,kind,0,0,code,ch);
        return proDispatcher.dispatchKeyEvent(event);
    }

    static void typeFrom(String source) {
        editor.setText(source); editor.setCaretPosition(source.length());
        editor.discardAllUndoableEdits();
    }

    static void checkTyping() {
        final int press=java.awt.event.KeyEvent.KEY_PRESSED, typed=java.awt.event.KeyEvent.KEY_TYPED;
        final int tab=java.awt.event.KeyEvent.VK_TAB, undef=java.awt.event.KeyEvent.VK_UNDEFINED;
        for (String[] pair:new String[][]{{"adid","addi"},{"sycall","syscall"},{"move $t0, $zreo","move $t0, $zero"}}) {
            typeFrom(pair[0]);
            check(key(typed,undef,' ') && editor.getText().equals(pair[1]+" "),"autocorrect: "+editor.getText());
            editor.undo(); check(editor.getText().equals(pair[0]),"autocorrect undo: "+editor.getText());
        }
        for (String text:new String[]{"# adid",".asciiz \"sycall","j adid","adid:","add",".macro adid\n.end_macro\nadid"}) {
            typeFrom(text); check(!key(typed,undef,' '),"unexpected rewrite "+text);
        }
        for (String[] pair:new String[][]{{"sysc","syscall"},{"move $t0, $zer","move $t0, $zero"},
            {"PrintItem: nop\njal Pri","PrintItem: nop\njal PrintItem"},{"  print_i","  li $v0, 1\n  syscall"}}) {
            typeFrom(pair[0]); check(key(press,tab,'\t'),"Tab unhandled");
            check(key(typed,undef,'\t'),"Tab repeated");
            check(editor.getText().equals(pair[1]),"completion: "+editor.getText());
            editor.undo(); check(editor.getText().equals(pair[0]),"completion undo");
        }
        typeFrom(".asc"); check(key(press,tab,'\t'),"directive menu");
        check(key(press,java.awt.event.KeyEvent.VK_DOWN,java.awt.event.KeyEvent.CHAR_UNDEFINED),"down");
        check(key(press,java.awt.event.KeyEvent.VK_ENTER,'\n') && editor.getText().equals(".asciiz"),"choose .asciiz");
        key(typed,undef,'\n');
        typeFrom(".asc"); key(press,tab,'\t');
        check(key(press,java.awt.event.KeyEvent.VK_ESCAPE,(char)27) && editor.getText().equals(".asc"),"cancel");
        typeFrom("    "); check(!key(press,tab,'\t'),"indent delegation");
    }

    static void otherTab() throws Exception {
        EditPane helper=ui(() -> {
            EditPane other=new EditPane(null) {
                public void updateUndoState() {}
                public void updateRedoState() {}
                public void displayCaretPosition(int position) {}
            };
            other.setPathname(new File(file.getParentFile(),"live-test-helper.inc").getPath());
            other.setFileStatus(FileStatus.NOT_EDITED);
            MARSTextEditingArea area=Attach.findEditor(other);
            AbstractDocument doc=(AbstractDocument)area.getDocument();
            for (DocumentListener l:doc.getDocumentListeners())
                if (l.getClass().getEnclosingClass()==EditPane.class) doc.removeDocumentListener(l);
            tabs.addTab("helper",other); tabs.setSelectedComponent(other);
            other.setSourceCode("helper: adid $t0, $t0, 1\n",true);
            tabs.setSelectedComponent(owner);
            editor.setText(".text\n.include \"live-test-helper.inc\"\njal hel");
            editor.setCaretPosition(editor.getText().length());
            check(key(java.awt.event.KeyEvent.KEY_PRESSED,java.awt.event.KeyEvent.VK_TAB,'\t'),"external label completion");
            check(editor.getText().endsWith("jal helper"),"wrong external completion");
            return other;
        });
        expect("1 error");
        ui(() -> {
            Diagnostic issue=(Diagnostic)rows.getModel().getElementAt(0);
            check(!issue.local && issue.file.endsWith("live-test-helper.inc"),"wrong external file "+issue);
            rows.setSelectedIndex(0); rows.getActionMap().get("goToIssue").actionPerformed(null);
            check(tabs.getSelectedComponent()==helper && "adid".equals(Attach.findEditor(helper).getSelectedText()),"external jump");
            Attach.findEditor(helper).replaceSelection("addi");
            tabs.setSelectedComponent(owner);
            return null;
        });
        expect("No issues");
    }

    public static void main(String[] args) throws Exception {
        try {
            plain = args.length > 1;
            file = new File(args[0]).getCanonicalFile();
            good = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).replace("\r\n", "\n");
            bad = good.replace("addi $t1, $t1, 1", "addi $t1, $banana, 1");
            check(!good.equals(bad), "missing sample instruction");
            TestFocusManager focus=new TestFocusManager();
            KeyboardFocusManager.setCurrentKeyboardFocusManager(focus);
            Typing.installDispatcher(); proDispatcher=focus.lastDispatcher();
            Globals.initialize(false);
            Settings prefs = Globals.getSettings();
            prefs.setBooleanSettingNonPersistent(Settings.EXTENDED_ASSEMBLER_ENABLED, true);
            prefs.setBooleanSettingNonPersistent(Settings.BARE_MACHINE_ENABLED, false);
            prefs.setBooleanSettingNonPersistent(Settings.ASSEMBLE_ALL_ENABLED, false);
            prefs.setBooleanSettingNonPersistent(Settings.EXCEPTION_HANDLER_ENABLED, false);
            MemoryConfigurations.setCurrentConfiguration(MemoryConfigurations.getConfigurationByName("Default"));
            prefs.setBooleanSettingNonPersistent(Settings.GENERIC_TEXT_EDITOR, plain);
            Globals.program = new MIPSprogram();
            ArrayList<String> paths = new ArrayList<>();
            paths.add(file.getPath());
            Globals.program.assemble(Globals.program.prepareFilesForAssembly(paths, file.getPath(), null), true);
            RegisterFile.resetRegisters();
            Globals.program.simulateStepAtPC(null);
            check(RegisterFile.getValue(9) == 1, "first FizzBuzz step failed");
            pausedPC = RegisterFile.getProgramCounter();
            addr = Memory.dataBaseAddress;
            Globals.memory.setWord(addr, 98765432);
            RegisterFile.updateRegister(8, 1234567);
            ui(() -> {
                // These callbacks ordinarily update frame menus and a caret label.
                owner = new EditPane(null) {
                    public void updateUndoState() {}
                    public void updateRedoState() {}
                    public void displayCaretPosition(int position) {}
                };
                check(find(owner, LiveDiagnostics.class, null) == null, "unexpected modified host");
                JMenu menu = new ToolLoader().buildToolsMenu();
                boolean discovered = false;
                for (int i = 0; i < menu.getItemCount(); i++) {
                    if ("MARS Pro Guide".equals(menu.getItem(i).getText())) discovered = true;
                }
                check(discovered, "stock Tools menu did not discover the extension");
                owner.setPathname(file.getPath());
                owner.setFileStatus(FileStatus.NOT_EDITED);
                editor = Attach.findEditor(owner);
                if (!plain) syntax = (JEditBasedTextArea) editor;
                // The stock save/menu listener needs a JFrame. Omit just this listener
                // in the offscreen test; keep the real editor, document and painter.
                AbstractDocument doc = (AbstractDocument) editor.getDocument();
                for (DocumentListener l : doc.getDocumentListeners()) {
                    if (l.getClass().getEnclosingClass() == EditPane.class) doc.removeDocumentListener(l);
                }
                tabs = new JTabbedPane();
                Attach.enable(tabs);
                tabs.addTab("FizzBuzz", owner);
                footer = find(owner, LiveDiagnostics.class, null);
                check(footer != null, "failed to attach to a newly opened tab");
                Attach.enable(tabs);
                check(footer == find(owner, LiveDiagnostics.class, null), "repeated activation duplicated the footer");
                rows = find(footer, JList.class, null);
                status = find(footer, JLabel.class, "Live check");
                host = new JPanel(new BorderLayout());
                host.add(tabs, BorderLayout.CENTER);
                host.setSize(850, 600);
                host.addNotify();
                layout(host);
                owner.setSourceCode(good, true);
                check(footer.isShowing(), "footer did not become visible");
                return null;
            });
            expect("No issues");
            ui(() -> { checkTyping(); editor.setText("adid $t0, $zero, 3"); return null; });
            expect("1 error");
            ui(() -> {
                JButton use;
                // Combo boxes also contain arrow buttons. Locate the quick-fix button by its label.
                use=button(footer,"Use addi");
                check(use!=null && use.isShowing(),"missing Use addi");
                use.doClick();
                check(editor.getText().equals("addi $t0, $zero, 3"),"quick fix was not applied");
                editor.undo(); check(editor.getText().startsWith("adid"),"quick fix undo");
                return null;
            });
            ui(() -> { editor.setText(bad); return null; });
            expect("1 error");
            ui(() -> {
                layout(host);
                check(rows.isShowing() && rows.getModel().getSize() == 1, "missing visible diagnostic");
                Diagnostic issue = (Diagnostic)rows.getModel().getElementAt(0);
                check(issue.line == 16 && issue.column == 15 && issue.message.contains("$banana"), issue.toString());
                Diagnostic.Span span = issue.locate(editor.getDocument());
                check(editor.getDocument().getText(span.start, span.end-span.start).equals("$banana"), "wrong text range");
                if (plain) {
                    check(((GenericTextArea)editor).getHighlighter().getHighlights().length > 0, "missing generic highlight");
                } else {
                    TextAreaPainter painter = syntax.getPainter();
                    syntax.setFirstLine(0);
                    int line = issue.line - 1;
                    int x1 = syntax.offsetToX(line, issue.column-1);
                    int x2 = syntax.offsetToX(line, issue.column-1 + "$banana".length());
                    int rowHeight = painter.getFontMetrics().getHeight();
                    int yTop = (line-syntax.getFirstLine())*rowHeight;
                    check(x2 > x1 && yTop < painter.getHeight(), "bad layout");
                    BufferedImage image = new BufferedImage(painter.getWidth(), painter.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics g = image.getGraphics(); g.setClip(0, 0, image.getWidth(), image.getHeight()); painter.paint(g); g.dispose();
                    int red = 0;
                    for (int y = yTop; y < yTop + rowHeight; y++)
                        for (int x = x1; x < x2; x++) if (image.getRGB(x,y) == EditorMarks.ERROR.getRGB()) red++;
                    check(red >= 5, "no red underline pixels");
                    MouseEvent hover = new MouseEvent(painter, MouseEvent.MOUSE_MOVED, 0, 0, (x1+x2)/2,
                            yTop + 2, 0, 0, 0, false, 0);
                    check(painter.getToolTipText(hover).contains("$banana"), "missing hover message");
                }
                Rectangle firstRow = rows.getCellBounds(0, 0);
                rows.dispatchEvent(new MouseEvent(rows, MouseEvent.MOUSE_CLICKED, 0, 0, firstRow.x + 2,
                        firstRow.y + 2, 0, 0, 1, false, MouseEvent.BUTTON1));
                check("$banana".equals(editor.getSelectedText()), "mouse did not select the operand");
                rows.setSelectedIndex(0);
                rows.getActionMap().get("goToIssue").actionPerformed(null);
                check("$banana".equals(editor.getSelectedText()), "navigation selected wrong text");
                editor.replaceSelection("$t1");
                check(rows.getModel().getSize() == 0, "stale diagnostic after correction");
                return null;
            });
            expect("No issues");
            ui(() -> {
                editor.setText(bad);
                return null;
            });
            expect("Checking MIPS\u2026"); // Cancel while a worker is in flight.
            ui(() -> { editor.setText(".text\n\tnop\n"); return null; });
            expect("No issues");
            Thread.sleep(200);
            ui(() -> {
                check(rows.getModel().getSize() == 0, "stale worker overwrote newer results");
                editor.setText(bad);
                tabs.addTab("Other tab", new JPanel());
                tabs.setSelectedIndex(1);
                return null;
            });
            Thread.sleep(750);
            ui(() -> {
                check(rows.getModel().getSize() == 0, "invisible tab populated");
                tabs.setSelectedComponent(owner);
                return null;
            });
            expect("1 error");
            otherTab();
            ui(() -> { host.removeNotify(); return null; });
            check(Globals.memory.getWord(addr) == 98765432 && RegisterFile.getValue(8)==1234567, "simulator state changed");
            check(RegisterFile.getProgramCounter() == pausedPC, "live check changed the paused PC");
            Globals.program.simulateStepAtPC(null);
            check(RegisterFile.getValue(10) == 101, "stepping after the live check failed");
            check(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).replace("\r\n","\n").equals(good), "example on disk changed");
            System.out.println((plain ? "Generic" : "Syntax") + " editor passed: live marks, quick fixes, keyboard completion, autocorrect, Undo, cross-tab navigation and simulator isolation.");
            System.exit(0);
        } catch (Throwable e) {
            e.printStackTrace();
            System.exit(1);
        }
    }
}
