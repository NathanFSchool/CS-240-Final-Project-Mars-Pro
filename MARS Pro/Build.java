import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipFile;
import java.nio.file.*;
import java.util.*;
import java.util.spi.ToolProvider;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Rebuild with the JDK by running "java Build.java" from the project folder. */
class Build {
    public static void main(String[] args) throws Exception {
        Path base = args.length == 0 ? Paths.get("Mars4_5.jar") : Paths.get(args[0]);
        Path source = Paths.get("src");
        if (!Files.isRegularFile(base) || !Files.isDirectory(source)) {
            throw new IOException("Run java Build.java followed by the path to Mars4_5.jar from the source folder.");
        }
        Path stage = Files.createTempDirectory(Paths.get("."), "mars-build-");
        try {
            Path classes = Files.createDirectory(stage.resolve("classes"));
            List<String> options = new ArrayList<>();
            if (Files.isRegularFile(Paths.get(System.getProperty("java.home"), "lib", "ct.sym"))) {
                options.addAll(Arrays.asList("--release", "8"));
            } else {
                options.addAll(Arrays.asList("-source", "8", "-target", "8"));
            }
            options.addAll(Arrays.asList("-Xlint:-options", "-encoding", "UTF-8",
                    "-classpath", base.toString(), "-sourcepath", source.toString(), "-d", classes.toString()));
            try (Stream<Path> files = Files.walk(source)) {
                files.filter(p -> p.toString().endsWith(".java")).sorted().map(Path::toString).forEach(options::add);
            }
            runTool("javac", options);
            // Stock 4.5 ships its own Java sources. Build a reader override for the worker
            // only. The GUI and simulator continue loading MIPSprogram from the user's JAR.
            Path helperSource = Files.createDirectories(stage.resolve("reader-src/mars")).resolve("MIPSprogram.java");
            try (ZipFile host = new ZipFile(base.toFile())) {
                String original = new String(host.getInputStream(host.getEntry("mars/MIPSprogram.java")).readAllBytes(), StandardCharsets.ISO_8859_1);
                String expected = "new FileReader(file)";
                if (original.indexOf(expected) < 0 || original.indexOf(expected)!=original.lastIndexOf(expected))
                    throw new IOException("Unsupported MARS source reader. Use Mars4_5.jar.");
                Files.writeString(helperSource, original.replace(expected,"cs240.marslive.Buffers.reader(file)"), StandardCharsets.UTF_8);
            }
            Path readerClasses = Files.createDirectory(stage.resolve("reader-classes"));
            List<String> reader = new ArrayList<>(options.subList(0,options.indexOf("-classpath")));
            reader.addAll(Arrays.asList("-classpath",classes+File.pathSeparator+base,"-sourcepath",stage.resolve("reader-src").toString(),
                "-d",readerClasses.toString(),helperSource.toString()));
            runTool("javac",reader);
            Path helper = stage.resolve("mars-pro-reader.jar");
            runTool("jar",Arrays.asList("cf",helper.toString(),"-C",readerClasses.toString(),".","MARSlicense.txt"));
            Files.createDirectories(Paths.get("lib"));
            Path jar = stage.resolve("MARS-Pro.jar");
            Path manifest = stage.resolve("MANIFEST.MF");
            Files.write(manifest, Arrays.asList("Manifest-Version: 1.0",
                    "Main-Class: cs240.marslive.Start", "Class-Path: Mars4_5.jar", ""));
            runTool("jar", Arrays.asList("cfm", jar.toString(), manifest.toString(), "-C", classes.toString(), ".", "-C", "resources", "guide.html", "MARSlicense.txt"));
            Files.move(helper,Paths.get("lib/mars-pro-reader.jar"),StandardCopyOption.REPLACE_EXISTING);
            Files.move(jar, Paths.get("MARS-Pro.jar"), StandardCopyOption.REPLACE_EXISTING);
            System.out.println("Built MARS-Pro.jar");
        } finally {
            List<Path> cleanup;
            try (Stream<Path> paths = Files.walk(stage)) {
                cleanup = paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList());
            }
            for (Path path : cleanup) Files.deleteIfExists(path);
        }
    }

    private static void runTool(String name, List<String> arguments) throws IOException {
        ToolProvider tool = ToolProvider.findFirst(name)
                .orElseThrow(() -> new IOException("Use a full JDK with " + name + " installed."));
        int exit = tool.run(System.out, System.err, arguments.toArray(new String[0]));
        if (exit != 0) throw new IOException(name + " failed with exit code " + exit);
    }
}
