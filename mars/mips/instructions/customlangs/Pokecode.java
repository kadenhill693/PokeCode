package mars.mips.instructions.customlangs;

import mars.*;
import mars.mips.hardware.*;
import mars.mips.instructions.*;
import mars.simulator.*;
import mars.util.*;

/**
 * Pokecode - a Pokemon-themed custom assembly language for MARS LE.
 *
 * HOW THIS FILE WORKS (for beginners)
 * -----------------------------------
 * MARS LE lets us add our own instructions by writing a class that extends
 * CustomAssembly. Each instruction is described with a BasicInstruction that
 * has FOUR parts:
 *
 *   1. An EXAMPLE of how it is written, e.g. "evolve $t1,$t2,$t3".
 *      MARS reads this example to learn the first word is the instruction name
 *      and what kind of operands follow ($t1 = register, -100 = number,
 *      label = a label, -100($t2) = offset(register)).
 *   2. A one-line DESCRIPTION shown in MARS's help.
 *   3. A 32-bit BINARY ENCODING TEMPLATE. 0s and 1s are fixed bits (the
 *      "opcode"). The letters f, s, t are "holes" filled with the FIRST,
 *      SECOND and THIRD operand from the example.
 *   4. SIMULATION CODE: Java that does what the instruction does.
 *
 * Every Pokecode instruction is exactly 32 bits, laid out like this:
 *
 *   R-type (registers only):  [opcode 6][rs 5][rt 5][rd 5][00000][000000]
 *   I-type (with a number):   [opcode 6][rs 5][rt 5][immediate 16]
 *   J-type (jump):            [opcode 6][target 26]
 *
 * Pokecode REPLACES the MIPS instruction set while it is selected in
 * Tools > Language Switcher, so only the instructions below exist.
 */
public class Pokecode extends CustomAssembly {

    @Override
    public String getName() {
        return "Pokecode";
    }

    @Override
    public String getDescription() {
        return "Pokemon-themed assembly: catch, evolve, faint, shout...";
    }

    /** Reads a register's current value. */
    private static int reg(int number) {
        return RegisterFile.getValue(number);
    }

    @Override
    protected void populate() {

        // ------------------------------------------------------------ STOP
        // opcode 000000, everything else 0  =>  the all-zero word is REST
        instructionList.add(new BasicInstruction("rest",
                "Rest : stop the program",
                BasicInstructionFormat.R_FORMAT,
                "000000 00000 00000 00000 00000 000000",
                st -> {
                    // Same trick MARS uses for its own "exit" service.
                    throw new ProcessingException();
                }));

        // ------------------------------------------------------ DATA MOVES
        instructionList.add(new BasicInstruction("catch $t1,-100",
                "Catch : set $t1 to a signed 16-bit number",
                BasicInstructionFormat.I_FORMAT,
                "000001 00000 fffff ssssssssssssssss",
                st -> {
                    int[] op = st.getOperands();
                    RegisterFile.updateRegister(op[0], op[1] << 16 >> 16);
                }));

        instructionList.add(new BasicInstruction("switch $t1,$t2",
                "Switch : copy $t2 into $t1",
                BasicInstructionFormat.R_FORMAT,
                "000010 sssss 00000 fffff 00000 000000",
                st -> {
                    int[] op = st.getOperands();
                    RegisterFile.updateRegister(op[0], reg(op[1]));
                }));

        // ------------------------------------------------------ ARITHMETIC
        // (no overflow trap: results wrap around in 32 bits)
        instructionList.add(new BasicInstruction("evolve $t1,$t2,$t3",
                "Evolve : set $t1 to $t2 plus $t3",
                BasicInstructionFormat.R_FORMAT,
                "000011 sssss ttttt fffff 00000 000000",
                st -> {
                    int[] op = st.getOperands();
                    RegisterFile.updateRegister(op[0], reg(op[1]) + reg(op[2]));
                }));

        instructionList.add(new BasicInstruction("hurt $t1,$t2,$t3",
                "Hurt : set $t1 to $t2 minus $t3",
                BasicInstructionFormat.R_FORMAT,
                "000100 sssss ttttt fffff 00000 000000",
                st -> {
                    int[] op = st.getOperands();
                    RegisterFile.updateRegister(op[0], reg(op[1]) - reg(op[2]));
                }));

        instructionList.add(new BasicInstruction("levelup $t1,-100",
                "Level up : add a signed 16-bit number to $t1",
                BasicInstructionFormat.I_FORMAT,
                "000101 00000 fffff ssssssssssssssss",
                st -> {
                    int[] op = st.getOperands();
                    RegisterFile.updateRegister(op[0], reg(op[0]) + (op[1] << 16 >> 16));
                }));

        // ----------------------------------------------------------- LOGIC
        instructionList.add(new BasicInstruction("tangle $t1,$t2,$t3",
                "Tangle : set $t1 to $t2 AND $t3 (bitwise)",
                BasicInstructionFormat.R_FORMAT,
                "000110 sssss ttttt fffff 00000 000000",
                st -> {
                    int[] op = st.getOperands();
                    RegisterFile.updateRegister(op[0], reg(op[1]) & reg(op[2]));
                }));

        instructionList.add(new BasicInstruction("merge $t1,$t2,$t3",
                "Merge : set $t1 to $t2 OR $t3 (bitwise)",
                BasicInstructionFormat.R_FORMAT,
                "000111 sssss ttttt fffff 00000 000000",
                st -> {
                    int[] op = st.getOperands();
                    RegisterFile.updateRegister(op[0], reg(op[1]) | reg(op[2]));
                }));

        instructionList.add(new BasicInstruction("flip $t1,$t2,$t3",
                "Flip : set $t1 to $t2 XOR $t3 (bitwise)",
                BasicInstructionFormat.R_FORMAT,
                "001000 sssss ttttt fffff 00000 000000",
                st -> {
                    int[] op = st.getOperands();
                    RegisterFile.updateRegister(op[0], reg(op[1]) ^ reg(op[2]));
                }));

        // ---------------------------------------------------------- MEMORY
        // The PC Box is MARS's memory. Addresses are bytes; a word must sit at
        // an address that is a multiple of 4 (otherwise: address error).
        instructionList.add(new BasicInstruction("withdraw $t1,-100($t2)",
                "Withdraw : set $t1 to the word in the PC Box at $t2 + offset",
                BasicInstructionFormat.I_FORMAT,
                "001001 ttttt fffff ssssssssssssssss",
                st -> {
                    int[] op = st.getOperands();
                    try {
                        RegisterFile.updateRegister(op[0],
                                Globals.memory.getWord(reg(op[2]) + op[1]));
                    } catch (AddressErrorException e) {
                        throw new ProcessingException(st, e);
                    }
                }));

        instructionList.add(new BasicInstruction("deposit $t1,-100($t2)",
                "Deposit : store $t1 into the PC Box at $t2 + offset",
                BasicInstructionFormat.I_FORMAT,
                "001010 ttttt fffff ssssssssssssssss",
                st -> {
                    int[] op = st.getOperands();
                    try {
                        Globals.memory.setWord(reg(op[2]) + op[1], reg(op[0]));
                    } catch (AddressErrorException e) {
                        throw new ProcessingException(st, e);
                    }
                }));

        // ---------------------------------------------------- CONTROL FLOW
        instructionList.add(new BasicInstruction("run target",
                "Run : jump to the instruction at the label",
                BasicInstructionFormat.J_FORMAT,
                "001011 ffffffffffffffffffffffffff",
                st -> {
                    int[] op = st.getOperands();
                    Globals.instructionSet.processJump(
                            (RegisterFile.getProgramCounter() & 0xF0000000) | (op[0] << 2));
                }));

        instructionList.add(new BasicInstruction("faint $t1,label",
                "Faint : jump to the label if $t1 is zero (HP hit zero)",
                BasicInstructionFormat.I_BRANCH_FORMAT,
                "001100 fffff 00000 ssssssssssssssss",
                st -> {
                    int[] op = st.getOperands();
                    if (reg(op[0]) == 0) {
                        Globals.instructionSet.processBranch(op[1]);
                    }
                }));

        instructionList.add(new BasicInstruction("alive $t1,label",
                "Alive : jump to the label if $t1 is NOT zero",
                BasicInstructionFormat.I_BRANCH_FORMAT,
                "001101 fffff 00000 ssssssssssssssss",
                st -> {
                    int[] op = st.getOperands();
                    if (reg(op[0]) != 0) {
                        Globals.instructionSet.processBranch(op[1]);
                    }
                }));

        instructionList.add(new BasicInstruction("weak $t1,label",
                "Weak : jump to the label if $t1 is negative (below zero)",
                BasicInstructionFormat.I_BRANCH_FORMAT,
                "001110 fffff 00000 ssssssssssssssss",
                st -> {
                    int[] op = st.getOperands();
                    if (reg(op[0]) < 0) {
                        Globals.instructionSet.processBranch(op[1]);
                    }
                }));

        // -------------------------------------------------------------- I/O
        instructionList.add(new BasicInstruction("shout $t1",
                "Shout : print $t1 as a signed number followed by a new line",
                BasicInstructionFormat.R_FORMAT,
                "001111 fffff 00000 00000 00000 000000",
                st -> {
                    int[] op = st.getOperands();
                    SystemIO.printString(reg(op[0]) + "\n");
                }));

        instructionList.add(new BasicInstruction("cry $t1",
                "Cry : print the low byte of $t1 as an ASCII character",
                BasicInstructionFormat.R_FORMAT,
                "010000 fffff 00000 00000 00000 000000",
                st -> {
                    int[] op = st.getOperands();
                    SystemIO.printString(Character.toString((char) (reg(op[0]) & 0xFF)));
                }));

        instructionList.add(new BasicInstruction("listen $t1",
                "Listen : read a whole number from the user into $t1",
                BasicInstructionFormat.R_FORMAT,
                "010001 fffff 00000 00000 00000 000000",
                st -> {
                    int[] op = st.getOperands();
                    try {
                        RegisterFile.updateRegister(op[0], SystemIO.readInteger(5));
                    } catch (NumberFormatException e) {
                        throw new ProcessingException(st,
                                "invalid integer input (listen)",
                                Exceptions.SYSCALL_EXCEPTION);
                    }
                }));
    }
}
