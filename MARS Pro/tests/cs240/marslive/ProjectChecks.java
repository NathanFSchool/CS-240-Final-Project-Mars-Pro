package cs240.marslive;

import java.awt.event.ActionEvent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.swing.*;
import mars.Globals;
import mars.Settings;
import mars.mips.hardware.MemoryConfigurations;

/** Exercises the same Java child process, snapshot protocol and run gate as the UI. */
public class ProjectChecks {
    static Map<File,String> buffers=new LinkedHashMap<>();
    static File main;
    static List<Diagnostic> check() throws Exception {
        CheckTask task=new CheckTask(LiveAssembler.command(main,true),new LinkedHashMap<>(buffers)) {};
        task.execute();
        return task.get(20,TimeUnit.SECONDS);
    }
    static void assertThat(boolean ok,Object reason) { if (!ok) throw new AssertionError(reason); }
    static void clean() throws Exception { List<Diagnostic> issues=check(); assertThat(issues.isEmpty(),issues); }
    static Diagnostic error(String contains) throws Exception {
        List<Diagnostic> issues=check();
        for (Diagnostic issue:issues) if (issue.message.contains(contains)) return issue;
        throw new AssertionError(issues);
    }
    static File file(Path folder,String name,String text) throws IOException {
        Path path=folder.resolve(name);
        Files.write(path,text.getBytes(StandardCharsets.UTF_8));
        return path.toFile();
    }
    static void runGate() {
        List<String> events=new ArrayList<>();
        Action asm=new AbstractAction() { public void actionPerformed(ActionEvent e) { events.add("assemble"); }};
        Action go=new AbstractAction() { public void actionPerformed(ActionEvent e) { events.add("run"); }};
        ProMenus.assembleAndRun(asm,go,null,()->true);
        ProMenus.assembleAndRun(asm,go,null,()->false);
        go.setEnabled(false);
        ProMenus.assembleAndRun(asm,go,null,()->true);
        assertThat(events.equals(Arrays.asList("assemble","run","assemble","assemble")),events);
    }
    public static void main(String[] args) throws Exception {
        Globals.initialize(false);
        MemoryConfigurations.setCurrentConfiguration(MemoryConfigurations.getConfigurationByName("Default"));
        Settings settings=Globals.getSettings();
        settings.setBooleanSettingNonPersistent(Settings.EXTENDED_ASSEMBLER_ENABLED,true);
        settings.setBooleanSettingNonPersistent(Settings.ASSEMBLE_ALL_ENABLED,false);
        settings.setBooleanSettingNonPersistent(Settings.EXCEPTION_HANDLER_ENABLED,false);
        Path folder=Paths.get(args[0]).toAbsolutePath();
        main=file(folder,"main file.asm","badDiskVersion\n");
        Path includes=Files.createDirectories(folder.resolve("inc dir"));
        File first=file(includes,"first.inc","badIncludeOnDisk\n");
        File leaf=file(includes,"leaf.inc","badLeafOnDisk\n");
        String lead=".include \"inc dir/first.inc\"\n.text\nmain: emit\nj target\n";
        buffers.put(main,lead);
        buffers.put(first,".include \"leaf.inc\"\n");
        buffers.put(leaf,".macro emit\nnop\n.end_macro\n.text\ntarget: nop\n");
        clean();
        buffers.put(leaf,"badUnsavedLeaf\n");
        Diagnostic d=error("badUnsavedLeaf");
        assertThat(!d.local && d.line==1 && Buffers.path(d.file).equals(leaf),d);
        assertThat(new String(Files.readAllBytes(leaf.toPath()),StandardCharsets.UTF_8).equals("badLeafOnDisk\n"),"draft reached disk");
        File sibling=file(folder,"other.s","badDiskSibling\n");
        buffers.put(main,".text\nmain: jal partner\n");
        buffers.put(sibling,".globl partner\npartner: jr $ra\n");
        error("partner");
        settings.setBooleanSettingNonPersistent(Settings.ASSEMBLE_ALL_ENABLED,true);
        clean();
        buffers.put(sibling,".globl partner\npartner: badSibling\n");
        d=error("badSibling");
        assertThat(!d.local && Buffers.path(d.file).equals(sibling),d);
        settings.setBooleanSettingNonPersistent(Settings.ASSEMBLE_ALL_ENABLED,false);
        buffers.remove(sibling);
        buffers.put(main,".text\nli $t0, 99\n"); clean();
        settings.setBooleanSettingNonPersistent(Settings.EXTENDED_ASSEMBLER_ENABLED,false);
        assertThat(!check().isEmpty(),"basic mode");
        settings.setBooleanSettingNonPersistent(Settings.EXTENDED_ASSEMBLER_ENABLED,true);
        buffers.put(main,".text\n.unknownDirective\n");
        settings.setBooleanSettingNonPersistent(Settings.WARNINGS_ARE_ERRORS,false);
        assertThat(check().get(0).warning,"directive warning");
        settings.setBooleanSettingNonPersistent(Settings.WARNINGS_ARE_ERRORS,true);
        assertThat(!check().get(0).warning,"warning severity");
        StringBuilder longFile=new StringBuilder();
        for (int i=0;i<8000;i++) longFile.append("# a comment\n");
        buffers.put(main,longFile+"nop\n"); clean();
        runGate();
        System.out.println("Passed unsaved nested includes, macros, directory assembly, file locations, settings, long input and run gating.");
    }
}
