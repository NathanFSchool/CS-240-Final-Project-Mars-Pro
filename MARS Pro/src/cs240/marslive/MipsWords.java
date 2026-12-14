package cs240.marslive;

import java.util.*;
import java.util.regex.*;
import mars.Globals;
import mars.assembler.Directives;
import mars.mips.hardware.Register;
import mars.mips.hardware.RegisterFile;
import mars.mips.instructions.Instruction;

/** The host supplies the instruction and directive dictionaries. Only reviewed typos auto-apply. */
final class MipsWords {
    private final SortedMap<String,String> instructions = new TreeMap<>();
    private final SortedSet<String> registers = new TreeSet<>(), directives = new TreeSet<>();
    private static final String IDENT = "[A-Za-z_.$][A-Za-z0-9_.$]*";
    private static final Pattern LABEL = Pattern.compile("\\s*(" + IDENT + ")\\s*:");
    private static final Pattern MACRO = Pattern.compile("\\s*\\.macro\\s+(" + IDENT + ")");
    private static final Map<String,String> TYPOS = new HashMap<>();
    static final Map<String,String> SNIPPETS = new TreeMap<>();
    static {
        String[][] pairs = {{"adid","addi"},{"addiuu","addiu"},{"sycall","syscall"},{"syscal","syscall"},
            {"sysclal","syscall"},{"mvoe","move"},{"$zreo","$zero"},{"$zeor","$zero"},{"$zro","$zero"}};
        for (String[] pair : pairs) TYPOS.put(pair[0], pair[1]);
        SNIPPETS.put("print_int", "li $v0, 1\nsyscall");
        SNIPPETS.put("print_string", "li $v0, 4\nsyscall");
        SNIPPETS.put("read_int", "li $v0, 5\nsyscall");
        SNIPPETS.put("exit_program", "li $v0, 10\nsyscall");
    }
    MipsWords() {
        for (Object obj : Globals.instructionSet.getInstructionList()) {
            Instruction i = (Instruction)obj;
            instructions.putIfAbsent(i.getName(), i.getExampleFormat());
        }
        for (Object obj : Directives.getDirectiveList()) directives.add(((Directives)obj).getName());
        for (Register r : RegisterFile.getRegisters()) registers.add(r.getName());
        for (int i=0; i<32; i++) { registers.add("$"+i); registers.add("$f"+i); }
    }

    static boolean word(char c) { return Character.isLetterOrDigit(c) || "_.$".indexOf(c) >= 0; }

    static final class Token {
        final int start, end;
        final String text, instruction, indent;
        final boolean opcode;
        Token(int start, int end, String text, String instruction, String indent, boolean opcode) {
            this.start=start; this.end=end; this.text=text; this.instruction=instruction;
            this.indent=indent; this.opcode=opcode;
        }
    }

    static Token at(String source, int end) {
        if (end <= 0 || end > source.length() || (end < source.length() && word(source.charAt(end)))) return null;
        int start=end;
        while (start>0 && word(source.charAt(start-1))) start--;
        if (start==end) return null;
        int line=source.lastIndexOf('\n',start-1)+1;
        String before=source.substring(line,start);
        char quote=0;
        for (int i=0; i<before.length(); i++) {
            char c=before.charAt(i);
            if (quote!=0) {
                if (c=='\\') i++;
                else if (c==quote) quote=0;
            } else if (c=='#') return null;
            else if (c=='"' || c=='\'') quote=c;
        }
        if (quote!=0) return null;
        int after=end;
        while (after<source.length() && (source.charAt(after)==' ' || source.charAt(after)=='\t')) after++;
        if (after<source.length() && source.charAt(after)==':') return null;
        Matcher labels=LABEL.matcher(before);
        int pos=0;
        while (labels.region(pos,before.length()).lookingAt()) pos=labels.end();
        String body=before.substring(pos).trim();
        String mnemonic=body.split("[\\s,]+",2)[0];
        String indent=before.substring(0,before.length()-before.replaceFirst("^\\s*","").length());
        return new Token(start,end,source.substring(start,end),mnemonic,indent,body.isEmpty());
    }

    static Set<String> symbols(Collection<String> sources, boolean macrosOnly) {
        Set<String> names=new TreeSet<>();
        for (String source:sources) for (String line:source.split("\n")) {
            Matcher macro=MACRO.matcher(line);
            if (macro.lookingAt()) names.add(macro.group(1));
            if (macrosOnly) continue;
            Matcher label=LABEL.matcher(line);
            int pos=0;
            while (label.region(pos,line.length()).lookingAt()) { names.add(label.group(1)); pos=label.end(); }
        }
        return names;
    }

    String automatic(Token t) {
        if (t==null) return null;
        String candidate=TYPOS.get(t.text);
        if (candidate==null) return null;
        if (t.opcode && instructions.containsKey(candidate)) return candidate;
        if (!t.opcode && instructions.containsKey(t.instruction) && registers.contains(candidate)) return candidate;
        return null;
    }

    List<String> complete(Token t, Collection<String> sources) {
        SortedSet<String> choices = new TreeSet<>();
        if (t==null) return new ArrayList<>();
        if (t.opcode) {
            if (t.text.startsWith(".")) choices.addAll(directives);
            else {
                choices.addAll(instructions.keySet());
                choices.addAll(symbols(sources,true));
                choices.addAll(SNIPPETS.keySet());
            }
        } else if (t.text.startsWith("$")) choices.addAll(registers);
        else choices.addAll(symbols(sources,false));
        choices.removeIf(s -> !s.startsWith(t.text) || (s.equals(t.text) && !SNIPPETS.containsKey(s)));
        return new ArrayList<>(choices);
    }

    // A single insertion, deletion, substitution, or adjacent transposition.
    static boolean near(String a,String b) {
        if (a.length()>b.length()) return near(b,a);
        int n=a.length(), m=b.length(), i=0;
        if (m-n>1 || a.equals(b)) return false;
        while (i<n && a.charAt(i)==b.charAt(i)) i++;
        if (m>n) return a.regionMatches(i,b,i+1,n-i);
        return a.regionMatches(i+1,b,i+1,n-i-1) ||
            (i+1<n && a.charAt(i)==b.charAt(i+1) && a.charAt(i+1)==b.charAt(i) && a.regionMatches(i+2,b,i+2,n-i-2));
    }

    List<String> fixes(Token t, Collection<String> sources) {
        if (t==null) return Collections.emptyList();
        Set<String> choices;
        if (t.opcode) choices=t.text.startsWith(".") ? directives : instructions.keySet();
        else if (t.text.startsWith("$")) choices=registers;
        else choices=symbols(sources,false);
        if (choices.contains(t.text)) return Collections.emptyList();
        List<String> result=new ArrayList<>();
        String curated=automatic(t);
        if (curated!=null) result.add(curated);
        for (String choice:choices) if (!choice.equals(curated) && near(t.text,choice)) result.add(choice);
        return result;
    }

    String explanation(Diagnostic issue, Token token) {
        String msg=issue.message.toLowerCase(Locale.ROOT);
        if (msg.contains("not found in symbol") || msg.contains("not defined"))
            return "Check the label spelling and whether its definition is part of this assembly.";
        if (msg.contains("not a recognized operator")) return "Check the instruction name or the spelling of a macro.";
        if (token!=null && token.text.startsWith("$") && !registers.contains(token.text))
            return "Use a register name such as $t0, $a0 or $zero.";
        String example=token==null ? null : instructions.get(token.opcode ? token.text : token.instruction);
        if (example!=null && (msg.contains("operand") || msg.contains("format")))
            return "Check the number and type of operands. One accepted form is " + example + ".";
        if (msg.contains("already defined")) return "This name has more than one definition. Give each label a unique name.";
        if (msg.contains("include")) return "Check the included filename and its path relative to the file containing .include.";
        return "";
    }
}
