package cs240.marslive;

import java.awt.*;
import java.awt.event.*;
import java.util.Collection;
import java.util.List;
import javax.swing.*;
import javax.swing.text.*;
import mars.venus.EditPane;
import mars.venus.editors.MARSTextEditingArea;
import mars.venus.editors.jeditsyntax.JEditTextArea;

/** Installs before MARS registers its own Tab dispatcher. Unhandled keys go back to MARS. */
final class Typing {
    static boolean autocorrect=true;
    private static boolean installed;
    private static final String KEY="marspro.typing";
    final MipsWords words=new MipsWords();
    final MARSTextEditingArea editor;
    final JTabbedPane tabs;
    final EditPane pane;
    private final JList<String> menu=new JList<>();
    private Popup popup;
    private MipsWords.Token pending;
    private char suppress;

    static void installDispatcher() {
        if (installed) return;
        installed=true;
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            Component c=e.getComponent();
            while (c!=null) {
                if (c instanceof JComponent) {
                    Object controller=((JComponent)c).getClientProperty(KEY);
                    if (controller instanceof Typing && ((Typing)controller).key(e)) { e.consume(); return true; }
                }
                c=c.getParent();
            }
            return false;
        });
    }

    Typing(JTabbedPane tabs,EditPane pane,MARSTextEditingArea editor) {
        this.tabs=tabs; this.pane=pane; this.editor=editor;
        JComponent component=(JComponent)editor;
        component.putClientProperty(KEY,this);
        component.addFocusListener(new FocusAdapter() {
            public void focusLost(FocusEvent e) { close(); suppress=0; }
        });
        component.addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) { close(); }
        });
        menu.setFocusable(false);
        menu.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    }

    Collection<String> sources() { return Buffers.capture(tabs,pane).values(); }

    void close() {
        if (popup!=null) popup.hide();
        popup=null;
        pending=null;
    }

    private static boolean editable(MARSTextEditingArea ed) {
        if (!((Component)ed).isEnabled()) return false;
        if (ed instanceof JTextComponent) return ((JTextComponent)ed).isEditable();
        return ((JEditTextArea)ed).isEditable();
    }

    static void replace(MARSTextEditingArea ed,MipsWords.Token t,String replacement) {
        if (!editable(ed)) return;
        String source=ed.getText();
        if (t.end>source.length() || !source.substring(t.start,t.end).equals(t.text)) return;
        ed.select(t.start,t.end);
        ed.doReplace(t.text,replacement,true); // Both stock editors group this replacement for Undo.
        ed.setCaretPosition(t.start+replacement.length());
    }

    boolean key(KeyEvent e) {
        char ch=e.getKeyChar();
        if (e.getID()==KeyEvent.KEY_TYPED && suppress!=0) {
            char old=suppress;
            suppress=0;
            if (ch==old) return true;
        }
        if (e.getID()==KeyEvent.KEY_RELEASED) { suppress=0; return false; }
        if (e.getModifiersEx()!=0 || editor.getSelectionStart()!=editor.getSelectionEnd()) {
            close();
            return false;
        }
        if (!editable(editor)) return false;
        if (e.getID()==KeyEvent.KEY_TYPED) {
            if (!autocorrect || " ,)".indexOf(ch)<0) return false;
            MipsWords.Token t=MipsWords.at(editor.getText(),editor.getCaretPosition());
            String correction=words.automatic(t);
            if (correction==null || (t.opcode && MipsWords.symbols(sources(),true).contains(t.text))) return false;
            replace(editor,t,correction+ch);
            return true;
        }
        if (e.getID()!=KeyEvent.KEY_PRESSED) return false;
        int key=e.getKeyCode();
        if (pending!=null && pending.end!=editor.getCaretPosition()) close();
        if (pending!=null) {
            int index=menu.getSelectedIndex(), count=menu.getModel().getSize();
            if (key==KeyEvent.VK_UP || key==KeyEvent.VK_DOWN) {
                int next=(index+(key==KeyEvent.VK_DOWN?1:count-1))%count;
                menu.setSelectedIndex(next); menu.ensureIndexIsVisible(next);
                return true;
            }
            if (key==KeyEvent.VK_TAB || key==KeyEvent.VK_ENTER) {
                MipsWords.Token t=pending;
                String choice=menu.getSelectedValue();
                close(); accept(t,choice);
                suppress=key==KeyEvent.VK_TAB?'\t':'\n';
                return true;
            }
            close();
            if (key==KeyEvent.VK_ESCAPE) return true;
        }
        if (key!=KeyEvent.VK_TAB) return false;
        MipsWords.Token t=MipsWords.at(editor.getText(),editor.getCaretPosition());
        if (t==null) return false;
        List<String> options=words.complete(t,sources());
        if (options.isEmpty()) return false;
        MenuSelectionManager.defaultManager().clearSelectedPath();
        if (options.size()==1) accept(t,options.get(0));
        else show(t,options);
        suppress='\t';
        return true;
    }

    private void accept(MipsWords.Token t,String choice) {
        String value=t.opcode ? MipsWords.SNIPPETS.get(choice) : null;
        replace(editor,t,value==null ? choice : value.replace("\n","\n"+t.indent));
    }

    private void show(MipsWords.Token t,List<String> options) {
        pending=t;
        menu.setListData(options.toArray(new String[0]));
        menu.setSelectedIndex(0);
        menu.setVisibleRowCount(Math.min(7,options.size()));
        JScrollPane scroller=new JScrollPane(menu);
        if (GraphicsEnvironment.isHeadless() || !((Component)editor).isShowing()) return;
        Component anchor=(Component)editor;
        Point point=new Point(2,anchor.getFontMetrics(anchor.getFont()).getHeight());
        if (editor instanceof JEditTextArea) {
            JEditTextArea area=(JEditTextArea)editor;
            int line=area.getLineOfOffset(t.end);
            anchor=area.getPainter();
            point.setLocation(area.offsetToX(line,t.end-area.getLineStartOffset(line)),
                    area.lineToY(line)+anchor.getFontMetrics(anchor.getFont()).getHeight());
        } else if (editor instanceof JTextComponent) {
            try {
                Rectangle caret=((JTextComponent)editor).modelToView(t.end);
                if (caret!=null) point.setLocation(caret.x,caret.y+caret.height);
            } catch (BadLocationException ignored) { }
        }
        SwingUtilities.convertPointToScreen(point,anchor);
        Rectangle screen=anchor.getGraphicsConfiguration().getBounds();
        Dimension size=scroller.getPreferredSize();
        int x=Math.max(screen.x,Math.min(point.x,screen.x+screen.width-size.width));
        int y=Math.max(screen.y,Math.min(point.y,screen.y+screen.height-size.height));
        popup=PopupFactory.getSharedInstance().getPopup(anchor,scroller,x,y);
        popup.show();
    }
}
