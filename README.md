# MARS Pro

MARS Pro adds live MIPS assembler diagnostics, suggested fixes, autocorrect, Tab completion, and an **Assemble and Run** button to MARS 4.5. It launches alongside a student's existing copy of MARS.

## Install on Windows 11

1. Download the release ZIP and extract the **MARS Pro** folder.
2. Copy your original `Mars4_5.jar` into that folder, beside `MARS-Pro.jar` and `Launch-MARS-Pro.cmd`. Keep the filename `Mars4_5.jar`.
3. Double-click `Launch-MARS-Pro.cmd`. Desktop Java 8 or newer is required.
4. Open **Help → MARS Pro Guide** inside the application, or see [README.txt](README.txt) for the full guide.

The download contains `MARS-Pro.jar`, `lib/mars-pro-reader.jar`, the launcher, source code, tests, and example programs. Supply your own original MARS JAR. Opening `Mars4_5.jar` directly starts regular MARS.

## Demo

- Open [`examples/FizzBuzz.asm`](examples/FizzBuzz.asm). Change `addi` on line 16 to `adid` and pause. Click the reported error and **Use addi** to fix it.
- Type `adid` followed by Space for autocorrect. Press Ctrl+Z to undo. Type `sysc` followed by Tab to complete `syscall`. Tab also completes registers, directives, labels in open tabs, and four syscall sequences.
- Open both files in [`examples/TwoFiles`](examples/TwoFiles). Change `li` in `Print.inc` to `badOp` without saving, then select `Main.asm`. The checker reports the issue in the included file. Click the message to jump to it.
- Use **Run → Assemble and Run** or the toolbar button. MARS saves the active file, asks before saving other edited named tabs, assembles, and runs when assembly succeeds.

The checker reads unsaved open tabs in a separate Java process and displays assembler errors and warnings while you edit. It uses the selected tab as the entry point for assembly. New supporting files need a saved filename so `.include` and directory assembly can find them. The toggle switches are in **Settings → MARS Pro** and apply to the current session.

## Source and verification

With a JDK 17 or 21 and your original `Mars4_5.jar` in the project folder:

```text
java Build.java
java Verify.java
```

`Build.java` builds the extension and the checker reader. `Verify.java` exercises both MARS editor modes, unsaved includes, completion and fixes, the assembly/run decision, simulator state, and the included examples. The packaged build was tested offscreen on Linux against a MARS 4.5 JAR with SHA-256 `ac340b676ba2b62246b9df77e62f81ad4447bcfd329ab539716bcd09950b7096`. Both classpaths printed all 100 expected FizzBuzz lines. The Windows launcher, visible keyboard popup, and desktop debugging controls still require a Windows 11 check. [README.txt](README.txt) includes a checklist for that check.

MARS was developed by Pete Sanderson and Kenneth Vollmar. Its original license is included in [MARSlicense.txt](MARSlicense.txt). The original MARS JAR is supplied by the user and is not modified by the launcher or build.
