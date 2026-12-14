package cs240.marslive;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.swing.JTabbedPane;
import mars.venus.EditPane;

/** Editor snapshots keyed by original paths, including paths reached by nested includes. */
public final class Buffers {
    private static final Map<File,String> WORKER = new HashMap<>();
    private Buffers() {}

    static File path(String name) {
        File file = new File(name);
        try { return file.getCanonicalFile(); }
        catch (IOException e) { return file.getAbsoluteFile().toPath().normalize().toFile(); }
    }

    static Map<File,String> capture(JTabbedPane tabs, EditPane active) {
        Map<File,String> result = new LinkedHashMap<>();
        for (int i = 0; i < tabs.getTabCount(); i++) {
            if (!(tabs.getComponentAt(i) instanceof EditPane)) continue;
            EditPane pane = (EditPane) tabs.getComponentAt(i);
            if (pane != active && pane.isNew()) continue;
            if (pane.getPathname() != null) result.put(path(pane.getPathname()), pane.getSource());
        }
        return result;
    }

    static void write(DataOutput out, Map<File,String> buffers) throws IOException {
        out.writeInt(buffers.size());
        for (Map.Entry<File,String> entry : buffers.entrySet()) {
            out.writeUTF(entry.getKey().getPath());
            byte[] text = entry.getValue().getBytes(StandardCharsets.UTF_8);
            out.writeInt(text.length);
            out.write(text);
        }
    }

    static void receive(DataInput in) throws IOException {
        int count = in.readInt();
        for (int i = 0; i < count; i++) {
            File file = path(in.readUTF());
            byte[] text = new byte[in.readInt()];
            in.readFully(text);
            WORKER.put(file, new String(text, StandardCharsets.UTF_8));
        }
    }

    /** Called only by the private copy of the source reader inside the checker JVM. */
    public static Reader reader(String name) throws IOException {
        String source = WORKER.get(path(name));
        return source == null ? new FileReader(name) : new StringReader(source);
    }
}
