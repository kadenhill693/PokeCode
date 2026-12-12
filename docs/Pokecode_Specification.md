---
title: "Pokecode — Language Specification"
---

# 1. Overview, goals, and platform

**Name:** Pokecode

**What it is:** a Pokémon-themed assembly language that runs inside **MARS LE** (the custom-language fork of the MARS MIPS simulator, https://github.com/johnaedelman/MARS-LE). Pokecode is defined by one Java file, `Pokecode.java`, which MARS LE loads through its *Language Switcher*. While Pokecode is selected, it **replaces** the MIPS instruction set: only the 18 Pokecode instructions exist.

**Goals**

1. Small enough to learn quickly: 18 instructions, three instruction layouts.
2. Easy to picture: registers are your *Party*, memory is the *PC Box*, and instructions are named for what Pokémon do.
3. A binary encoding with **no conflicts**: every instruction has its own 6-bit opcode.

| Property | Value |
|---|---|
| Word size | 32 bits (registers, memory words, and instructions are all 32 bits) |
| Instruction size | 32 bits, always |
| Registers | MARS's 32 registers (`$zero`, `$t0`…`$t9`, `$gp`, …). Pokecode programs mainly use `$t0`–`$t7`, the *Party* |
| Data memory | MARS memory: byte-addressable, 32-bit addresses. The *PC Box* is the memory that `$gp` points into |
| Program memory | MARS text segment, starting at address `0x00400000`, separate from data |
| Flags | **None.** Branches test a register directly (like MIPS `beq`/`bltz`) |

# 2. Registers (the Party)

MARS fixes the register names, so a Pokecode program always writes `$t0`, `$t1`, … The Pokémon names below are *nicknames for comments and documentation only*.

| Register | Number | Nickname | | Register | Number | Nickname |
|---|---|---|---|---|---|---|
| `$t0` | 8  | PIKACHU    | | `$t4` | 12 | EEVEE   |
| `$t1` | 9  | CHARMANDER | | `$t5` | 13 | SNORLAX |
| `$t2` | 10 | SQUIRTLE   | | `$t6` | 14 | MEW     |
| `$t3` | 11 | BULBASAUR  | | `$t7` | 15 | MEWTWO  |

`$zero` (register 0) always reads as 0 and ignores writes. `$gp` (register 28) starts at `0x10008000` and is the base address used for the PC Box in the examples. All other registers start at 0.

# 3. Memory model

- **PC Box = MARS data memory.** `withdraw` reads a 32-bit word; `deposit` writes one. The address is `register + offset`, for example `0($gp)` or `4($gp)`.
- **Words must be aligned:** the address must be a multiple of 4, otherwise MARS reports an address error (§8).
- **Unused memory reads as 0.**
- Instructions live in a separate text segment starting at `0x00400000`; a program cannot modify its own instructions.

# 4. Execution model

Pokecode uses MARS's *fetch–decode–execute* loop:

1. **Fetch** the 32-bit instruction at the program counter (PC). The PC starts at `0x00400000`.
2. **Decode** it: the first 6 bits (the *opcode*) say which instruction it is; the remaining bits hold registers or numbers.
3. **Execute** it.
4. PC = PC + 4, unless a jump or branch was taken.

**Branches** (`faint`, `alive`, `weak`) store a signed 16-bit offset counted in *instructions*: offset = (target address − (address of the branch + 4)) ÷ 4. **`run`** stores the 26-bit target address ÷ 4 (an absolute jump). The assembler computes both from a *label* (a name followed by `:`).

**Stopping:** `rest` stops the program. Running past the last instruction also stops it quietly. MARS has no automatic limit on loops in the GUI (press **Stop**); on the command line a step limit can be given.

**Arithmetic wraps silently** in 32 bits (no overflow error): 2,147,483,647 + 1 becomes −2,147,483,648.

# 5. Source syntax

```
# a comment runs to the end of the line
label:                        # a label names the next instruction
mnemonic operand, operand     # one instruction per line
```

- Mnemonics are not case-sensitive (`EVOLVE` = `evolve`). Commas between operands are optional but recommended.
- Registers are written `$t0`, `$gp`, … Numbers are decimal (`42`, `-1`) or hex (`0x2A`). A number operand must fit in a **signed 16-bit** value: −32768 to 32767.
- Memory operands are written `offset($register)`.
- Labels: letters, digits and `_`, not starting with a digit.

# 6. Instruction set (18 instructions)

Notation: *rd* = destination register, *rs/rt* = source registers, *imm* = signed 16-bit number. "Flags / side effects" is **none** for every instruction except where stated, because Pokecode has no flags.

| Category | Instruction | Syntax | Meaning | Flags / side effects |
|---|---|---|---|---|
| Stop | `rest` | `rest` | Stop the program | Ends the run |
| Data | `catch` | `catch $t1, imm` | $t1 ← imm | none |
| Data | `switch` | `switch $t1, $t2` | $t1 ← $t2 | none |
| Arithmetic | `evolve` | `evolve $t1, $t2, $t3` | $t1 ← $t2 + $t3 | none (wraps) |
| Arithmetic | `hurt` | `hurt $t1, $t2, $t3` | $t1 ← $t2 − $t3 | none (wraps) |
| Arithmetic | `levelup` | `levelup $t1, imm` | $t1 ← $t1 + imm | none (wraps) |
| Logic | `tangle` | `tangle $t1, $t2, $t3` | $t1 ← $t2 AND $t3 (bitwise) | none |
| Logic | `merge` | `merge $t1, $t2, $t3` | $t1 ← $t2 OR $t3 | none |
| Logic | `flip` | `flip $t1, $t2, $t3` | $t1 ← $t2 XOR $t3 | none |
| Memory | `withdraw` | `withdraw $t1, off($t2)` | $t1 ← word at address $t2 + off | Address error if unaligned or outside memory |
| Memory | `deposit` | `deposit $t1, off($t2)` | word at address $t2 + off ← $t1 | Address error if unaligned or outside memory |
| Control | `run` | `run label` | Jump to label | none |
| Control | `faint` | `faint $t1, label` | Jump if $t1 = 0 ("HP hit zero") | none |
| Control | `alive` | `alive $t1, label` | Jump if $t1 ≠ 0 | none |
| Control | `weak` | `weak $t1, label` | Jump if $t1 < 0 (negative) | none |
| I/O | `shout` | `shout $t1` | Print $t1 as a signed number, then a new line | Writes to the Run I/O console |
| I/O | `cry` | `cry $t1` | Print the low 8 bits of $t1 as an ASCII character | Writes to the console |
| I/O | `listen` | `listen $t1` | Read a whole number from the user into $t1 | Reads from the console; error if not a number |

**Comparing two numbers:** subtract, then test the result — for example `hurt $t2, $t0, $t1` followed by `weak $t2, a_is_smaller`. (This is reliable unless the subtraction itself overflows 32 bits.)

# 7. Binary encoding

Every instruction is 32 bits. There are three layouts; every instruction's first 6 bits are a unique opcode.

```
R-type  (registers):  | opcode 6 | rs 5 | rt 5 | rd 5 | 00000 | 000000 |
I-type  (a number):   | opcode 6 | rs 5 | rt 5 |     immediate 16      |
J-type  (jump):       | opcode 6 |           target 26                 |
```

Unused fields are always written as 0s. In the table below, "operand 1/2/3" mean the first, second and third things written after the mnemonic.

## Encoding table

| Opcode (dec) | Opcode (bin) | Instruction | Layout | Field contents |
|---|---|---|---|---|
| 0  | 000000 | `rest`     | R | all other bits 0 (the whole word is `0x00000000`) |
| 1  | 000001 | `catch`    | I | rs=0, rt=operand 1, immediate=operand 2 |
| 2  | 000010 | `switch`   | R | rs=operand 2, rt=0, rd=operand 1 |
| 3  | 000011 | `evolve`   | R | rs=operand 2, rt=operand 3, rd=operand 1 |
| 4  | 000100 | `hurt`     | R | rs=operand 2, rt=operand 3, rd=operand 1 |
| 5  | 000101 | `levelup`  | I | rs=0, rt=operand 1, immediate=operand 2 |
| 6  | 000110 | `tangle`   | R | rs=operand 2, rt=operand 3, rd=operand 1 |
| 7  | 000111 | `merge`    | R | rs=operand 2, rt=operand 3, rd=operand 1 |
| 8  | 001000 | `flip`     | R | rs=operand 2, rt=operand 3, rd=operand 1 |
| 9  | 001001 | `withdraw` | I | rs=base register, rt=operand 1, immediate=offset |
| 10 | 001010 | `deposit`  | I | rs=base register, rt=operand 1, immediate=offset |
| 11 | 001011 | `run`      | J | target = label address ÷ 4 |
| 12 | 001100 | `faint`    | I | rs=operand 1, rt=0, immediate=branch offset |
| 13 | 001101 | `alive`    | I | rs=operand 1, rt=0, immediate=branch offset |
| 14 | 001110 | `weak`     | I | rs=operand 1, rt=0, immediate=branch offset |
| 15 | 001111 | `shout`    | R | rs=operand 1, all else 0 |
| 16 | 010000 | `cry`      | R | rs=operand 1, all else 0 |
| 17 | 010001 | `listen`   | R | rs=operand 1, all else 0 |
| 18–63 | — | *(unused)* | — | not an instruction while Pokecode is selected |

**Why no two instructions conflict:** the opcodes 0–17 are all different, so the first 6 bits always identify exactly one instruction. All other bits are read only *after* that.

## Worked examples (checked against MARS's own output)

| Source | Binary (opcode / rs / rt / low 16 bits) | Hex |
|---|---|---|
| `catch $t0, 5` | `000001 00000 01000 0000000000000101` | `0x04080005` |
| `catch $t0, -1` | `000001 00000 01000 1111111111111111` | `0x0408FFFF` |
| `evolve $t1, $t2, $t3` | `000011 01010 01011 0100100000000000` | `0x0D4B4800` |
| `withdraw $t1, 8($t2)` | `001001 01010 01001 0000000000001000` | `0x25490008` |
| `rest` | `000000 00000 00000 0000000000000000` | `0x00000000` |

*(For `evolve`, the low 16 bits are rd=01001 (`$t1`) then 00000 then 000000. For the J-type `run`, the last 26 bits are one number, not separate fields.)*

Full listing of one example of every instruction: `results/machine_code_every_instruction.txt`.

# 8. Example programs and expected output

Full files are in `pokecode_examples/`.

## Example 1 — `hello.asm`: Pikachu announces itself

Prints "PIKACHU!" one character at a time with `catch` and `cry` (the numbers are ASCII codes: 80 = P, 73 = I, 75 = K, 65 = A, 67 = C, 72 = H, 85 = U, 33 = !, 10 = new line).

```
catch $t0, 80
cry $t0
...          (same pattern for 73 75 65 67 72 85 33 10)
rest
```

**Expected output:** `PIKACHU!`

## Example 2 — `sum.asm`: training montage

Adds 10 + 9 + … + 1 with a loop, deposits the total in the PC Box, withdraws it, and shouts it.

```
catch $t0, 0               # total = 0
catch $t1, 10              # counter = 10
loop:
evolve $t0, $t0, $t1       # total = total + counter
levelup $t1, -1            # counter = counter - 1
alive $t1, loop            # counter not zero? go around again
deposit $t0, 0($gp)        # PC Box slot 0 = total
withdraw $t2, 0($gp)       # $t2 = PC Box slot 0
shout $t2
rest
```

**Expected output:** `55`   (10+9+8+7+6+5+4+3+2+1 = 55)

## Example 3 — `larger.asm`: which is bigger?

Reads two numbers and prints the larger one.

```
listen $t0                 # a
listen $t1                 # b
hurt $t2, $t0, $t1         # t2 = a - b
weak $t2, b_bigger         # negative means a < b
shout $t0                  # a >= b
rest
b_bigger:
shout $t1
rest
```

**Expected output:** input `7` then `12` → `12`. Input `12` then `7` → `12`. Input `5` then `5` → `5`.

# 9. Invalid programs and required error messages

MARS LE produces these messages itself; Pokecode requires that each of these mistakes is reported and that the program does not run. The texts below are the real messages (copied from MARS; full copies in `results/error_messages.txt`).

## Assembler errors (the program is not run)

| # | Mistake | Invalid example | Required message |
|---|---|---|---|
| E1 | Unknown instruction | `zap $t0` | `"zap" is not a recognized operator` |
| E2 | Too few operands | `evolve $t0, $t1` | `"evolve": Too few or incorrectly formatted operands. Expected: evolve $t1,$t2,$t3` |
| E3 | Too many operands | `switch $t0, $t1, $t2` | `"switch": Too many or incorrectly formatted operands. Expected: switch $t1,$t2` |
| E4 | Number where a register is needed | `catch 5, 6` | `"5": operand is of incorrect type` |
| E5 | Register that does not exist | `catch $q9, 1` | `"$q9": operand is of incorrect type` |
| E6 | Number outside −32768…32767 | `catch $t0, 40000` | `"40000": operand is out of range` |
| E7 | Jump to a label that does not exist | `run nowhere` | `Symbol "nowhere" not found in symbol table.` |
| E8 | Same label defined twice | `a: rest` … `a: rest` | `label "a" already defined` |
| E9 | MIPS instruction (not in Pokecode) | `addi $t0, $t0, 1` | `"addi" is not a recognized operator` |
| E10 | Memory operand missing `offset($reg)` | `withdraw $t0, 4` | `"withdraw": Too few or incorrectly formatted operands. Expected: withdraw $t1,-100($t2)` |

Each message begins with `Error in <file> line N column M:` and is followed by `Processing terminated due to errors.`

## Simulator (runtime) errors

| # | Mistake | Example | Message |
|---|---|---|---|
| R1 | Word address not a multiple of 4 | `catch $t0, 1` then `withdraw $t1, 0($t0)` | `Runtime exception at 0x00400004: fetch address not aligned on word boundary 0x00000001` |
| R2 | Address outside memory | `withdraw $t1, 0($zero)` | `Runtime exception at 0x00400000: address out of range 0x00000000` |
| R3 | `listen` given something that is not a whole number | typing `abc` | `Runtime exception at 0x00400000: invalid integer input (listen)` |
| R4 | Infinite loop | `loop: run loop` | No error by design. GUI: press **Stop**. Command line with a step limit: `Program terminated when maximum step limit 1000 reached.` |

# 10. Initial automated test cases

*(This section describes the 45 tests from the Part I snapshot. The final suite has 57 tests: the same 45 plus 12 for the two Route 1 programs. See the README.)*

Implemented in `PokecodeTests.java` — **45 tests**, each run in real MARS LE with Pokecode selected. Run with `java PokecodeTests` (see the README).

| Group | Tests | What is checked |
|---|---|---|
| 1. Encoding | 3 | The exact 32-bit word for every instruction; commas optional; case-insensitive mnemonics |
| 2. Examples | 6 | hello, sum, and larger (inputs 7/12, 12/7, equal 5/5, negatives −3/−9) match expected output |
| 3. Normal behaviour and edge cases | 20 | Each instruction's meaning; negative numbers; largest/smallest 16-bit numbers; 32-bit wraparound; `$zero`; PC Box slots independent; unused slot reads 0; every branch taken **and** not taken; `rest` stops; running off the end |
| 4. Invalid programs (assembler) | 11 | E1–E10 above (plus a too-small number) |
| 5. Invalid programs (runtime) | 5 | Unaligned and out-of-range `withdraw`/`deposit`; non-numeric `listen`; infinite loop stopped by step limit |

# 11. Design decisions and limitations

- Pokecode **replaces** MIPS while selected, so MIPS conveniences such as `syscall`, `li`, and `la` do not exist; Pokecode provides its own `rest`, `shout`, `cry`, and `listen`.
- Register names are fixed by MARS. The Pokémon names are documentation nicknames, not names the assembler understands.
- No flags: branches test one register, so comparisons use `hurt` first. Subtraction wraps, so comparing numbers more than 2³¹ apart can give the wrong answer.
- `withdraw`/`deposit` handle whole 32-bit words only.

# 12. Sources and collaboration

*(Edit this section so it matches your course's rules before submitting.)*

- MARS and MARS LE: Pete Sanderson and Kenneth Vollmar; the custom-language fork by John Edelman, Jun Law and Dominic Dabish (https://github.com/johnaedelman/MARS-LE). The example language file `ExampleCustomLanguage.java` in that repository was used as the template.
- Claude (an AI assistant made by Anthropic) helped draft the language design, the Java language file, the test suite and this document. I ran the programs and tests myself and I understand the design.
