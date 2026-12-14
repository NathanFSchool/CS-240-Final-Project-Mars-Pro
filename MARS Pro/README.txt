MARS Pro | Live error checking for MIPS assembly
CS 240 project for MARS 4.5

Start on Windows 11
1. Right-click MARS-Pro.zip, choose Extract All, and open the MARS Pro folder.
2. Copy your original Mars4_5.jar into that folder, beside MARS-Pro.jar and
   Launch-MARS-Pro.cmd. Keep the original filename exactly as supplied.
3. Double-click Launch-MARS-Pro.cmd. You need desktop Java 8 or newer.
   You can also open a terminal here and run: java -jar MARS-Pro.jar
4. Choose File > Open and select examples\FizzBuzz.asm. Open Help > MARS Pro
   Guide for examples and keyboard controls.

What to try
* Find an error before assembly. In FizzBuzz, change "addi" on line 16 to "adid".
  Pause before typing a space. Click the error to select the word, then click
  Use addi. A single Ctrl+Z restores the original spelling. Look in the message
  list for MARS's original wording and below it for an explanation when available.
* Autocorrect. At the start of an instruction, type "adid" and press Space.
  Try "mvoe" or "sycall". In a register operand, "$zreo" followed by a comma
  becomes "$zero,". Space, comma and closing parenthesis trigger the check.
  A short reviewed list controls automatic changes. The checker offers other
  close spellings as manual choices. Toggle autocorrect under Settings > MARS Pro.
* Complete a word. Type "sysc" and press Tab for syscall. Type "move $t0, $zer"
  and press Tab for $zero. Try ".asc" for directives and "jal Pri" in FizzBuzz
  for labels. When several matches fit, use Up or Down and accept with Tab or
  Enter. Esc closes the list. If nothing matches, MARS handles Tab normally.
* Insert a syscall sequence. Type "read_i" at the start of an instruction and
  press Tab. This inserts service 5 followed by syscall. Other sequences are
  print_int, print_string and exit_program. Prepare $a0 before either print
  sequence. Read integer returns its result in $v0.
* Check unsaved project files. Open examples\TwoFiles\Main.asm and Print.inc.
  In Print.inc, replace "li" with "badOp" and leave the edit unsaved. Select
  Main.asm. Click its new diagnostic to jump back to the line in Print.inc.
  Undo the edit, return to Main.asm and watch the error clear.
* Run. Click Assemble and Run on the toolbar or in the Run menu. A new file
  prompts for Save As. The active file is saved before assembly. If other named
  tabs have edits, the extension asks before saving them together. Cancel stops
  the run. On successful assembly MARS opens Execute and runs the program.
  Assembly errors stay in MARS Messages. Normal Go, Step and Reset still use
  the stock MARS actions. One-click assembly starts a fresh run.

How checking works
A short pause (550 ms) starts an assembly in a separate Java process. The
visible tab is the assembly entry point. The checker uses an in-memory copy of
each open named file that MARS reads, including nested includes, a configured
exception handler and directory assembly when enabled. Closed dependencies
come from disk. Save new supporting files once so MARS has paths for them.
Switch to your main tab to check includes or macros in the context of the full
program. Matching label names for Tab are collected from the open named tabs
and the active tab. The assembler determines which labels are actually in scope.

Red marks indicate errors. Amber marks indicate warnings. The listing shows
the file and line for external messages. Click a row or select it and press
Enter to go to that location when available. The syntax editor draws a wavy
underline, and the generic editor colors the affected text. While you edit,
older results are discarded. Checks stop after 15 seconds and report an
unavailable status. The checker does not execute your code. Incorrect answers,
infinite loops and many runtime errors need debugging. Settings > MARS Pro
lets you turn off live checks or autocorrect for the current session.

Files and removal
MARS-Pro.jar contains the editor add-on. lib\mars-pro-reader.jar is loaded
only in the background checker and lets the existing assembler read unsaved
source by its real filename. Keep both in their extracted locations. The
launcher and the build read your Mars4_5.jar without modifying it.
To use stock MARS, open Mars4_5.jar directly. To uninstall, keep that JAR and
any .asm or .inc work you want, then remove the downloaded folder. Back up any
programs you edited inside the example folders first.

Source and repeatable checks
The src folder contains the extension's Java source, resources contains the
in-app guide, and tests contains the integration tests. MARSlicense.txt credits
the original authors. Build.java generates the private checker reader from the
source that the original MARS 4.5 JAR ships. The simulator loads its own reader.

With a desktop JDK 17 or 21, open a terminal in this folder and run:
    java Build.java
    java Verify.java

The prebuilt extension targets Java 8. Rebuilding and running the test driver
use a JDK. Normal use needs only desktop Java and your original JAR.

Automated verification
Verify.java exercises both real MARS editor components offscreen. It checks
marks, error navigation, manual fixes, keyboard completion, autocorrect, Undo,
unsaved includes, macro and directory assembly, cross-tab jumps, stale checks,
and simulator registers, memory and stepping. It checks the success/failure
gate used for Assemble and Run, compares FizzBuzz output with stock MARS across
all 100 lines, and runs the two-file and console-input examples.
The reference Mars4_5.jar used in testing had this SHA-256:
ac340b676ba2b62246b9df77e62f81ad4447bcfd329ab539716bcd09950b7096

Windows 11 desktop verification checklist
These final desktop checks are provided for the target computer.
[ ] Extract under a folder name containing spaces. Place Mars4_5.jar next to
    the launcher. Double-click it and confirm the MARS Pro window opens.
[ ] Open Help > MARS Pro Guide. Use the FizzBuzz exercise. Confirm that the
    underline, quick-fix button, completion list, arrows, Tab and Undo work.
[ ] Assemble and Run FizzBuzz. Look in Run I/O for the sequence from 1 to 100
    with Fizz, Buzz and FizzBuzz substitutions. Introduce a bad opcode, click
    the same button and confirm assembly errors appear without a new run.
[ ] Run TwoFiles\Main.asm for 42. Try the unsaved include exercise above.
[ ] Run ConsoleInput\ReadInteger.asm. Enter 41 when asked and expect 42.
[ ] Assemble FizzBuzz with the ordinary Assemble action, set a breakpoint on
    the first instruction under Loop and press Go. Inspect $t1 and the Data
    Segment, single-step, then reset. Confirm ordinary debugging works.
[ ] Open the original Mars4_5.jar directly. Confirm stock MARS opens and
    FizzBuzz still runs. To check the JAR's hash in PowerShell, run:
        Get-FileHash .\Mars4_5.jar -Algorithm SHA256
