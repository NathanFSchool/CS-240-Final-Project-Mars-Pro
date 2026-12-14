import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.spi.ToolProvider;
import java.util.stream.*;

/** Run with java Verify.java from an extracted MARS Pro folder with the original JAR. */
class Verify {
    static final String JAVA=Paths.get(System.getProperty("java.home"),"bin",
        File.separatorChar=='\\'?"java.exe":"java").toString();
    static Path temp;

    static String run(String... args) throws Exception {
        return runWithInput("",args);
    }

    static String runWithInput(String input,String... args) throws Exception {
        List<String> cmd=new ArrayList<>(Arrays.asList(JAVA,"-Djava.awt.headless=true",
            "-Djava.util.prefs.userRoot="+temp.resolve("prefs")));
        cmd.addAll(Arrays.asList(args));
        Process p=new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try (OutputStream stdin=p.getOutputStream()) { stdin.write(input.getBytes(StandardCharsets.UTF_8)); }
        String output=new String(p.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
        if (p.waitFor()!=0) throw new AssertionError(Arrays.toString(args)+"\n"+output);
        return output.replace("\r\n","\n");
    }

    public static void main(String[] args) throws Exception {
        temp=Files.createTempDirectory("MARS Pro checks ");
        try {
            List<String> javac=new ArrayList<>(Arrays.asList("-encoding","UTF-8","-classpath","MARS-Pro.jar","-d",temp.toString()));
            try (Stream<Path> src=Files.walk(Paths.get("tests"))) {
                src.filter(p->p.toString().endsWith(".java")).map(Path::toString).forEach(javac::add);
            }
            if (ToolProvider.findFirst("javac").orElseThrow().run(System.out,System.err,javac.toArray(new String[0]))!=0)
                throw new AssertionError("Test compilation failed");
            String cp=temp+File.pathSeparator+"MARS-Pro.jar";
            for (String mode:Arrays.asList("syntax","generic")) {
                List<String> command=new ArrayList<>(Arrays.asList("-cp",cp,"cs240.marslive.EditorIntegration","examples/FizzBuzz.asm"));
                if (mode.equals("generic")) command.add(mode);
                String output=run(command.toArray(new String[0]));
                System.out.println(output.trim().substring(output.trim().lastIndexOf('\n')+1));
            }
            System.out.print(run("-cp",cp,"cs240.marslive.ProjectChecks",temp.toString()));
            StringBuilder expected=new StringBuilder();
            for (int n=1;n<=100;n++) expected.append(n%15==0?"FizzBuzz":n%3==0?"Fizz":n%5==0?"Buzz":n).append('\n');
            for (String jar:Arrays.asList("Mars4_5.jar","MARS-Pro.jar")) {
                String result=run("-cp",jar,"Mars","nc","examples/FizzBuzz.asm").trim();
                if (!result.equals(expected.toString().trim())) throw new AssertionError("Unexpected FizzBuzz output from "+jar+": "+result);
            }
            if (!run("-cp","MARS-Pro.jar","Mars","nc","examples/TwoFiles/Main.asm").trim().equals("42"))
                throw new AssertionError("Two-file example should print 42");
            if (!runWithInput("41\n","-cp","MARS-Pro.jar","Mars","nc","examples/ConsoleInput/ReadInteger.asm").trim().equals("42"))
                throw new AssertionError("Console input example should print 42");
            System.out.println("Both classpaths printed all 100 expected FizzBuzz lines. Include and console-input examples printed 42.");
        } finally {
            try (Stream<Path> files=Files.walk(temp)) {
                for(Path file:files.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) Files.deleteIfExists(file);
            }
        }
    }
}
