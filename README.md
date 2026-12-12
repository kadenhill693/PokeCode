# Pokecode

**Pokecode is a Pokémon-themed assembly language, built as a custom language for [MARS LE](https://github.com/johnaedelman/MARS-LE)** (a fork of the MARS MIPS simulator that lets you add your own instruction sets). Registers are your *Party*, memory is the *PC Box*, and instructions are named after what Pokémon do: `catch`, `evolve`, `faint`, `shout`.

> **Project goal:** design a small assembly language with a clean binary encoding, implement it so real programs run, and test it thoroughly, including invalid programs.

## The language in one table

| Category | Instructions |
|---|---|
| Stop | `rest` |
| Data | `catch $t0, 5` (load a number), `switch $t0, $t1` (copy) |
| Arithmetic | `evolve` (add), `hurt` (subtract), `levelup` (add a number) |
| Logic | `tangle` (AND), `merge` (OR), `flip` (XOR) |
| Memory (PC Box) | `withdraw $t0, 4($gp)` (load), `deposit $t0, 4($gp)` (store) |
| Control flow | `run` (jump), `faint $t0, label` (jump if zero), `alive $t0, label` (jump if not zero), `weak $t0, label` (jump if negative) |
| Input / output | `shout` (print number), `cry` (print character), `listen` (read number) |

**18 instructions, 32 bits each:** a 6-bit opcode (each instruction has its own, so no two conflict), then registers and/or a 16-bit number. Full details and the encoding table: [`docs/Pokecode_Specification.md`](docs/Pokecode_Specification.md).

## What is in this repository

| Path | What it is |
|---|---|
| `mars/mips/instructions/customlangs/Pokecode.java` | **The language itself** (source): every instruction's syntax, binary encoding and behavior |
| `mars/mips/instructions/customlangs/Pokecode.jar` | Prebuilt version of the above (compiled for Java 11 and up) |
| `PokecodeTests.java` | **57 automated tests** (run Pokecode inside real MARS LE) |
| `pokecode_examples/` | Five example programs (`.asm`) with their inputs (`.in`) and expected outputs (`.out`) |
| `results/` | Recorded results: test output, example runs, machine code, error messages |
| `docs/` | Language specification and design notes |

The folder layout deliberately matches MARS LE, so you can copy it straight on top of a MARS LE folder.

## How to run it

**You need:** Java 17+ with the JDK (`java -version` and `javac -version` must both work) and a copy of MARS LE (<https://github.com/johnaedelman/MARS-LE>, green **Code** button → **Download ZIP**, then unzip).

1. **Copy this repo's files into your MARS LE folder** (the one containing `Mars.jar`): `PokecodeTests.java`, the `pokecode_examples` folder, and the two `Pokecode` files into `mars/mips/instructions/customlangs/`.
2. **Open a terminal in the MARS LE folder** and build the language (turns `Pokecode.java` into `Pokecode.jar`; lots of `warning:` lines are normal):
   ```
   java -jar BuildCustomLang.jar Pokecode
   ```
   It ends with `[SUCCESS] JAR built successfully!`
3. **Start MARS:** `java Mars`
4. **Run a program:** *File → Open* a file from `pokecode_examples` → *Tools → Language Switcher → Select Language → Pokecode* → if the editor goes blank, open the file again (Pokecode stays selected) → *Run → Assemble* → *Run → Go*. Input for `listen` is typed into the **Run I/O** panel at the bottom.
5. **Run the tests** (about two minutes):
   ```
   javac PokecodeTests.java
   java PokecodeTests
   ```
   The last line should read `Ran 57 tests: 57 passed, 0 failed.`

To just **inspect** the project without running it, read `Pokecode.java` (each instruction is one clearly commented block) and the files in `results/`.

## Route 1: two nontrivial programs written in Pokecode

### Example 1: `battle.asm`, a Pikachu vs Charmander battle simulator
Reads four numbers (each Pokémon's HP and attack damage). The two take turns attacking (Pikachu first) until one faints (HP 0 or below). Prints the defender's HP after every attack, the winner, and the number of rounds. Uses input, loops, subtraction, and three kinds of branching.

| Input (one per line) | Expected | Actual |
|---|---|---|
| `35 12 39 10` | `27 25 15 15 3 5 -9`, `PIKACHU WINS`, `4` | matches |
| `20 10 10 5` (HP lands on exactly 0) | `0`, `PIKACHU WINS`, `1` | matches |
| `10 1 100 10` (the other Pokémon wins) | `99 0`, `CHARMANDER WINS`, `1` | matches |

### Example 2: `fib.asm`, an evolution chain stored in the PC Box
Reads *n*, builds the first *n* Fibonacci numbers (0, 1, 1, 2, 3, 5, …), **stores each in memory** with a moving pointer, then reads them back **in reverse** from memory and prints them.

| Input | Expected | Actual |
|---|---|---|
| `10` | `34 21 13 8 5 3 2 1 1 0` | matches |
| `0` and `-3` | nothing printed | matches |
| `48` (overflow) | first line `-1323752223` (32-bit wraparound) | matches |

Full side-by-side results: [`results/route1_demo_runs.txt`](results/route1_demo_runs.txt). The three simpler programs `hello.asm`, `sum.asm` and `larger.asm` are also included.

## Test results

**57 tests, 57 passed** (see [`results/test_results.txt`](results/test_results.txt)). 16 of them test invalid input.

| Group | Tests | Covers |
|---|---|---|
| Encoding | 3 | exact 32-bit machine word for all 18 instructions; optional commas; case-insensitive names |
| Examples (Part I) | 6 | `hello`, `sum`, `larger` (normal, reversed, equal, negative inputs) |
| Route 1 programs | 12 | `battle` (4 cases) and `fib` (8 cases: n = 0, 1, 2, 10, 30, 47, 48, negative) |
| Behavior and edge cases | 20 | every instruction, negatives, 16-bit limits, 32-bit wraparound, `$zero`, memory slots, every branch taken and not taken |
| Invalid programs (assembler) | 11 | unknown instruction, wrong operand count or type, bad register, number out of range, undefined/duplicate label, MIPS instruction not allowed |
| Invalid programs (runtime) | 5 | unaligned and out-of-range memory access, text typed for `listen`, infinite loop stopped by step limit |

As a sanity check, with the language jar removed all tests fail.

## Limitations

- Pokecode **replaces** MIPS while selected, so MIPS's `syscall`, `li` and `la` do not exist.
- MARS fixes register names (`$t0`, …); the Pokémon names exist only as nicknames in comments and docs.
- Memory access is whole 32-bit words at addresses divisible by 4.
- Arithmetic wraps silently on 32-bit overflow (shown by `fib.asm` with n ≥ 48).
- There are no flags, so comparing two numbers means subtracting and testing the result; this can be wrong if the subtraction itself overflows.
- Typing letters into `listen` stops the program with an error rather than asking again.

## Credits and acknowledgments

- **MARS** by Pete Sanderson and Kenneth Vollmar (Missouri State University). **MARS LE** by John Edelman, Jun Law and Dominic Dabish; its `ExampleCustomLanguage.java` and `BuildCustomLang` tool were used as the starting point.
- Pokémon names are used for fun and for a student project; Pokémon is a trademark of Nintendo, Game Freak and The Pokémon Company, who are not affiliated with this project.
- Claude (an AI assistant made by Anthropic) helped design the language, write `Pokecode.java`, the test suite and the documentation. The author ran and checked the work.
