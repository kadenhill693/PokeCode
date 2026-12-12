import mars.*;
import mars.mips.instructions.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Automated tests for Pokecode (a custom language inside MARS LE).
 *
 * HOW IT WORKS
 * Every test writes a small Pokecode program to a temporary .asm file, starts
 * a fresh copy of MARS LE on the command line with the Pokecode language
 * selected (the same switch as Tools > Language Switcher), and then checks
 * what came out. So these tests use the REAL MARS assembler and simulator.
 *
 * RUN (from the MARS-LE folder, after building Pokecode.jar):
 *     javac PokecodeTests.java
 *     java PokecodeTests
 */
public class PokecodeTests {

    // ------------------------------------------------------------------
    // CHILD MODE: "java PokecodeTests --child <normal MARS args>"
    // Selects Pokecode, then hands over to MARS's command-line launcher.
    // ------------------------------------------------------------------
    private static void child(String[] marsArgs) {
        Globals.initialize(false);
        boolean found = false;
        for (CustomAssembly c : LanguageLoader.assemblyList) {
            c.enabled = c.getName().equals("Pokecode");
            found |= c.enabled;
        }
        if (!found) {
            System.err.println("Pokecode language not found. Did you build Pokecode.jar?");
            System.exit(3);
        }
        Globals.instructionSet.populate();
        new MarsLaunch(marsArgs);
    }

    // ------------------------------------------------------------------
    // Test plumbing
    // ------------------------------------------------------------------
    private static int passed = 0, failed = 0;
    private static Path tmp;
    private static int fileCounter = 0;

    private static String src(String... lines) {
        return String.join("\n", lines) + "\n";
    }

    private static class Result {
        String out = "", err = "";
    }

    /** Runs MARS in a fresh JVM. extra = options placed before the file name. */
    private static Result runMars(String source, String stdin, String... extra) throws Exception {
        Path file = tmp.resolve("t" + (fileCounter++) + ".asm");
        Files.write(file, source.getBytes(StandardCharsets.UTF_8));
        List<String> cmd = new ArrayList<>();
        cmd.add(Paths.get(System.getProperty("java.home"), "bin", "java").toString());
        cmd.add("-cp");
        cmd.add(".");
        cmd.add("PokecodeTests");
        cmd.add("--child");
        cmd.add("nc");
        cmd.addAll(Arrays.asList(extra));
        cmd.add(file.toString());
        Process p = new ProcessBuilder(cmd).start();
        try (OutputStream os = p.getOutputStream()) {
            os.write(stdin.getBytes(StandardCharsets.UTF_8));
        }
        final Result r = new Result();
        Thread errReader = new Thread(() -> {
            try { r.err = new String(p.getErrorStream().readAllBytes(), StandardCharsets.UTF_8); }
            catch (IOException e) { /* ignore */ }
        });
        errReader.start();
        r.out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor(60, TimeUnit.SECONDS);
        errReader.join();
        return r;
    }

    private static String trimEnd(String s) {
        return s.replace("\r", "").replaceAll("\\s+$", "");
    }

    private static void report(String name, boolean ok, String detail) {
        if (ok) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
            System.out.println("      " + detail.replace("\n", "\n      "));
        }
    }

    /** A valid program: its output must match exactly (ignoring trailing blank lines). */
    private static void expectOutput(String name, String source, String stdin, String expected) throws Exception {
        Result r = runMars(source, stdin);
        boolean ok = trimEnd(r.out).equals(trimEnd(expected)) && !r.err.contains("Error");
        report(name, ok, "expected: [" + trimEnd(expected) + "]\nactual:   [" + trimEnd(r.out)
                + "]\nstderr:   " + trimEnd(r.err));
    }

    /** An invalid program: MARS must report this message and stop. */
    private static void expectError(String name, String source, String stdin, String fragment) throws Exception {
        Result r = runMars(source, stdin);
        String all = r.out + r.err;
        boolean ok = all.contains(fragment) && all.contains("Processing terminated due to errors");
        report(name, ok, "expected message containing: [" + fragment + "]\nactual:\n" + trimEnd(all));
    }

    /** Assemble only and compare the machine-code words (hex, one per line). */
    private static void expectEncoding(String name, String source, String... words) throws Exception {
        Path dump = tmp.resolve("dump" + (fileCounter++) + ".txt");
        Result r = runMars(source, "", "a", "dump", ".text", "HexText", dump.toString());
        List<String> got = Files.exists(dump) ? Files.readAllLines(dump) : new ArrayList<String>();
        List<String> want = Arrays.asList(words);
        report(name, got.equals(want), "expected: " + want + "\nactual:   " + got + "\nstderr: " + trimEnd(r.err));
    }


    /** Expected output of fib.asm: the first n Fibonacci numbers, last one first (32-bit wraparound). */
    private static String fibExpected(int n) {
        int[] f = new int[Math.max(n, 0)];
        int prev = 0, cur = 1;
        for (int i = 0; i < n; i++) { f[i] = prev; int next = prev + cur; prev = cur; cur = next; }
        StringBuilder sb = new StringBuilder();
        for (int i = n - 1; i >= 0; i--) sb.append(f[i]).append("\n");
        return sb.toString();
    }

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------
    // The tests
    // ------------------------------------------------------------------
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--child")) {
            child(Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        tmp = Files.createTempDirectory("pokecode_tests");
        String ex = "pokecode_examples/";

        System.out.println("=== 1. ENCODING: instruction -> 32-bit machine word ===");
        expectEncoding("encoding of every instruction",
                src("top: rest", "catch $t0, 5", "catch $t0, -1", "switch $t1, $t2",
                    "evolve $t1, $t2, $t3", "hurt $t1, $t2, $t3", "levelup $t1, -1",
                    "tangle $t1, $t2, $t3", "merge $t1, $t2, $t3", "flip $t1, $t2, $t3",
                    "withdraw $t1, 8($t2)", "deposit $t1, 8($t2)", "run top",
                    "faint $t0, here", "here: alive $t0, here", "weak $t0, here",
                    "shout $t0", "cry $t0", "listen $t0"),
                "00000000", "04080005", "0408ffff", "09404800", "0d4b4800", "114b4800",
                "1409ffff", "194b4800", "1d4b4800", "214b4800", "25490008", "29490008",
                "2c100000", "31000000", "3500ffff", "3900fffe", "3d000000", "41000000",
                "45000000");
        expectEncoding("commas are optional (same machine code)",
                src("evolve $t1 $t2 $t3"), "0d4b4800");
        expectEncoding("mnemonics are case-insensitive",
                src("EVOLVE $t1, $t2, $t3"), "0d4b4800");

        System.out.println("\n=== 2. THE THREE MODULE 1 EXAMPLE PROGRAMS ===");
        expectOutput("example 1: hello.asm", read(ex + "hello.asm"), "", read(ex + "hello.out"));
        expectOutput("example 2: sum.asm", read(ex + "sum.asm"), "", read(ex + "sum.out"));
        expectOutput("example 3: larger.asm (7, 12)", read(ex + "larger.asm"), read(ex + "larger.in"), read(ex + "larger.out"));
        expectOutput("example 3: larger.asm (12, 7)", read(ex + "larger.asm"), "12\n7\n", "12");
        expectOutput("example 3: larger.asm (equal 5, 5)", read(ex + "larger.asm"), "5\n5\n", "5");
        expectOutput("example 3: larger.asm (negatives -3, -9)", read(ex + "larger.asm"), "-3\n-9\n", "-3");


        System.out.println("\n=== 2b. ROUTE 1 PROGRAMS: battle.asm and fib.asm ===");
        String battle = read(ex + "battle.asm");
        String fib = read(ex + "fib.asm");
        expectOutput("battle.asm: Pikachu wins after 4 rounds (35,12,39,10)", battle, read(ex + "battle.in"), read(ex + "battle.out"));
        expectOutput("battle.asm: HP lands on exactly 0 (20,10,10,5)", battle, "20\n10\n10\n5\n", "0\nPIKACHU WINS\n1");
        expectOutput("battle.asm: Charmander wins in round 1 (10,1,100,10)", battle, "10\n1\n100\n10\n", "99\n0\nCHARMANDER WINS\n1");
        expectOutput("battle.asm: three-round fight (3,1,3,1)", battle, "3\n1\n3\n1\n", "2\n2\n1\n1\n0\nPIKACHU WINS\n3");
        expectOutput("fib.asm: n = 10 (example)", fib, read(ex + "fib.in"), read(ex + "fib.out"));
        expectOutput("fib.asm: n = 1 prints only 0", fib, "1\n", "0");
        expectOutput("fib.asm: n = 2 prints 1 then 0", fib, "2\n", "1\n0");
        expectOutput("fib.asm: n = 0 prints nothing", fib, "0\n", "");
        expectOutput("fib.asm: negative n prints nothing", fib, "-3\n", "");
        expectOutput("fib.asm: n = 30 (larger memory use)", fib, "30\n", fibExpected(30));
        expectOutput("fib.asm: n = 47 (largest value that fits in 32 bits)", fib, "47\n", fibExpected(47));
        expectOutput("fib.asm: n = 48 (values wrap around to negative)", fib, "48\n", fibExpected(48));

        System.out.println("\n=== 3. NORMAL BEHAVIOUR AND EDGE CASES ===");
        expectOutput("catch a negative number",
                src("catch $t0, -1", "shout $t0", "rest"), "", "-1");
        expectOutput("catch largest and smallest 16-bit numbers",
                src("catch $t0, 32767", "shout $t0", "catch $t0, -32768", "shout $t0", "rest"), "", "32767\n-32768");
        expectOutput("switch copies a register",
                src("catch $t0, 42", "switch $t1, $t0", "shout $t1", "rest"), "", "42");
        expectOutput("evolve adds",
                src("catch $t0, 2", "catch $t1, 3", "evolve $t2, $t0, $t1", "shout $t2", "rest"), "", "5");
        expectOutput("hurt subtracts (result can be negative)",
                src("catch $t0, 3", "catch $t1, 5", "hurt $t2, $t0, $t1", "shout $t2", "rest"), "", "-2");
        expectOutput("levelup adds a constant (also negative)",
                src("catch $t0, 10", "levelup $t0, 5", "levelup $t0, -20", "shout $t0", "rest"), "", "-5");
        expectOutput("tangle / merge / flip (12 and 10)",
                src("catch $t0, 12", "catch $t1, 10",
                    "tangle $t2, $t0, $t1", "shout $t2",
                    "merge $t2, $t0, $t1", "shout $t2",
                    "flip $t2, $t0, $t1", "shout $t2", "rest"), "", "8\n14\n6");
        expectOutput("32-bit wraparound: 2^31 becomes the most negative number",
                src("catch $t0, 1", "catch $t1, 31",
                    "loop: evolve $t0, $t0, $t0", "levelup $t1, -1", "alive $t1, loop",
                    "shout $t0", "rest"), "", "-2147483648");
        expectOutput("$zero always reads as 0",
                src("catch $zero, 5", "shout $zero", "rest"), "", "0");
        expectOutput("deposit/withdraw: PC Box slots are independent",
                src("catch $t0, 11", "catch $t1, 22",
                    "deposit $t0, 0($gp)", "deposit $t1, 4($gp)",
                    "withdraw $t2, 0($gp)", "withdraw $t3, 4($gp)",
                    "shout $t2", "shout $t3", "rest"), "", "11\n22");
        expectOutput("withdraw from a never-used slot gives 0",
                src("withdraw $t0, 100($gp)", "shout $t0", "rest"), "", "0");
        expectOutput("faint jumps when the register is zero",
                src("catch $t0, 0", "faint $t0, hit", "catch $t1, 1", "shout $t1", "rest",
                    "hit: catch $t1, 2", "shout $t1", "rest"), "", "2");
        expectOutput("faint does NOT jump when the register is not zero",
                src("catch $t0, 9", "faint $t0, hit", "catch $t1, 1", "shout $t1", "rest",
                    "hit: catch $t1, 2", "shout $t1", "rest"), "", "1");
        expectOutput("alive jumps when the register is not zero",
                src("catch $t0, 9", "alive $t0, hit", "catch $t1, 1", "shout $t1", "rest",
                    "hit: catch $t1, 2", "shout $t1", "rest"), "", "2");
        expectOutput("weak: negative jumps, zero and positive do not",
                src("catch $t0, -1", "weak $t0, a", "catch $t1, 0", "shout $t1",
                    "a: catch $t0, 0", "weak $t0, b", "catch $t1, 1", "shout $t1",
                    "b: catch $t0, 1", "weak $t0, c", "catch $t1, 2", "shout $t1",
                    "c: rest"), "", "1\n2");
        expectOutput("run jumps over code unconditionally",
                src("run skip", "catch $t0, 1", "shout $t0", "skip: catch $t0, 2", "shout $t0", "rest"), "", "2");
        expectOutput("cry prints a character, shout adds a newline",
                src("catch $t0, 90", "cry $t0", "shout $t0", "rest"), "", "Z90");
        expectOutput("listen reads a negative number",
                src("listen $t0", "shout $t0", "rest"), "-5\n", "-5");
        expectOutput("instructions after rest never run",
                src("catch $t0, 1", "shout $t0", "rest", "shout $t0"), "", "1");
        expectOutput("dropping off the end of the program stops it quietly",
                src("catch $t0, 7", "shout $t0"), "", "7");

        System.out.println("\n=== 4. INVALID PROGRAMS: ASSEMBLER ERRORS ===");
        expectError("unknown instruction", src("zap $t0", "rest"), "", "\"zap\" is not a recognized operator");
        expectError("too few operands", src("evolve $t0, $t1", "rest"), "", "Too few or incorrectly formatted operands. Expected: evolve $t1,$t2,$t3");
        expectError("too many operands", src("switch $t0, $t1, $t2", "rest"), "", "Too many or incorrectly formatted operands. Expected: switch $t1,$t2");
        expectError("number where a register is needed", src("catch 5, 6", "rest"), "", "\"5\": operand is of incorrect type");
        expectError("register that does not exist", src("catch $q9, 1", "rest"), "", "\"$q9\": operand is of incorrect type");
        expectError("number too big for 16 bits", src("catch $t0, 40000", "rest"), "", "\"40000\": operand is out of range");
        expectError("number too small for 16 bits", src("catch $t0, -32769", "rest"), "", "\"-32769\": operand is out of range");
        expectError("jump to a label that does not exist", src("run nowhere", "rest"), "", "Symbol \"nowhere\" not found in symbol table");
        expectError("same label defined twice", src("a: rest", "a: rest"), "", "label \"a\" already defined");
        expectError("MIPS instruction is not part of Pokecode", src("addi $t0, $t0, 1", "rest"), "", "\"addi\" is not a recognized operator");
        expectError("withdraw needs offset(register) form", src("withdraw $t0, 4", "rest"), "", "Too few or incorrectly formatted operands. Expected: withdraw $t1,-100($t2)");

        System.out.println("\n=== 5. INVALID PROGRAMS: RUNTIME ERRORS AND SAFETY STOPS ===");
        expectError("withdraw from an address that is not a multiple of 4",
                src("catch $t0, 1", "withdraw $t1, 0($t0)", "rest"), "", "not aligned on word boundary");
        expectError("withdraw from an address outside memory",
                src("withdraw $t1, 0($zero)", "rest"), "", "address out of range 0x00000000");
        expectError("deposit to an address outside memory",
                src("deposit $t1, 0($zero)", "rest"), "", "address out of range 0x00000000");
        expectError("listen given text instead of a number",
                src("listen $t0", "rest"), "abc\n", "invalid integer input (listen)");
        Result loop = runMars(src("loop: run loop"), "", "1000");
        report("infinite loop is stopped by the step limit",
                (loop.out + loop.err).contains("maximum step limit 1000 reached"), trimEnd(loop.out + loop.err));

        System.out.println("\n----------------------------------------");
        System.out.println("Ran " + (passed + failed) + " tests: " + passed + " passed, " + failed + " failed.");
        System.exit(failed == 0 ? 0 : 1);
    }
}
