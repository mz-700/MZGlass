package org.tbc.glass;

import java.util.Collections;
import java.util.IdentityHashMap;

import org.tbc.glass.expressions.Expression;
import org.tbc.glass.expressions.Instruction;
import org.tbc.glass.expressions.IntegerLiteral;
import org.tbc.glass.instructions.*;
import org.tbc.glass.instructions.Error;

public class GlobalScope extends Scope {

	private final java.util.Set<InstructionFactory> cpuInstructions = Collections.newSetFromMap(new IdentityHashMap<>());

	public GlobalScope() {
		super();
		setAddress(IntegerLiteral.ZERO);

		addCpuInstruction("adc", new Adc());
		addCpuInstruction("add", new Add());
		addCpuInstruction("and", new And());
		addCpuInstruction("bit", new Bit());
		addCpuInstruction("_mi", new ConsoleMemoryInput());
		addCpuInstruction("_mo", new ConsoleMemoryOutput());
		addCpuInstruction("_ri", new ConsoleRegisterInput());
		addCpuInstruction("_ro", new ConsoleRegisterOutput());
		addCpuInstruction("_si", new ConsoleStringInput());
		addCpuInstruction("_so", new ConsoleStringOutput());
		addCpuInstruction("call", new Call());
		addCpuInstruction("ccf", new Ccf());
		addCpuInstruction("cp", new Cp());
		addCpuInstruction("cpd", new Cpd());
		addCpuInstruction("cpdr", new Cpdr());
		addCpuInstruction("cpi", new Cpi());
		addCpuInstruction("cpir", new Cpir());
		addCpuInstruction("cpl", new Cpl());
		addCpuInstruction("daa", new Daa());
		addBuiltInSymbol("db", new Instruction(new Db(), new Scope(this)));
		addBuiltInSymbol("dd", new Instruction(new Dd(), new Scope(this)));
		addCpuInstruction("dec", new Dec());
		addCpuInstruction("di", new Di());
		addCpuInstruction("djnz", new Djnz());
		addBuiltInSymbol("ds", new Instruction(new Ds(), new Scope(this)));
		addBuiltInSymbol("dw", new Instruction(new Dw(), new Scope(this)));
		addCpuInstruction("ei", new Ei());
		addCpuInstruction("ex", new Ex());
		addCpuInstruction("exx", new Exx());
		addCpuInstruction("halt", new Halt());
		addCpuInstruction("im", new Im());
		addCpuInstruction("in", new In());
		addCpuInstruction("inc", new Inc());
		addCpuInstruction("ind", new Ind());
		addCpuInstruction("indr", new Indr());
		addCpuInstruction("ini", new Ini());
		addCpuInstruction("inir", new Inir());
		addCpuInstruction("jp", new Jp());
		addCpuInstruction("jr", new Jr());
		addCpuInstruction("ld", new Ld());
		addCpuInstruction("ldd", new Ldd());
		addCpuInstruction("lddr", new Lddr());
		addCpuInstruction("ldi", new Ldi());
		addCpuInstruction("ldir", new Ldir());
		addCpuInstruction("mulub", new Mulub());
		addCpuInstruction("muluw", new Muluw());
		addBuiltInSymbol("mz_asc", new Instruction(new MzAsc(), new Scope(this)));
		addBuiltInSymbol("mz_disp", new Instruction(new MzDisp(), new Scope(this)));
		addCpuInstruction("neg", new Neg());
		addCpuInstruction("nop", new Nop());
		addCpuInstruction("or", new Or());
		addCpuInstruction("otdr", new Otdr());
		addCpuInstruction("otir", new Otir());
		addCpuInstruction("out", new Out());
		addCpuInstruction("outi", new Outi());
		addCpuInstruction("outd", new Outd());
		addCpuInstruction("pop", new Pop());
		addCpuInstruction("push", new Push());
		addCpuInstruction("res", new Res());
		addCpuInstruction("ret", new Ret());
		addCpuInstruction("reti", new Reti());
		addCpuInstruction("retn", new Retn());
		addCpuInstruction("rl", new Rl());
		addCpuInstruction("rla", new Rla());
		addCpuInstruction("rlc", new Rlc());
		addCpuInstruction("rlca", new Rlca());
		addCpuInstruction("rld", new Rld());
		addCpuInstruction("rr", new Rr());
		addCpuInstruction("rra", new Rra());
		addCpuInstruction("rrc", new Rrc());
		addCpuInstruction("rrca", new Rrca());
		addCpuInstruction("rrd", new Rrd());
		addCpuInstruction("rst", new Rst());
		addCpuInstruction("sbc", new Sbc());
		addCpuInstruction("scf", new Scf());
		addCpuInstruction("set", new Set());
		addCpuInstruction("sla", new Sla());
		addCpuInstruction("sra", new Sra());
		addCpuInstruction("srl", new Srl());
		addCpuInstruction("sub", new Sub());
		addCpuInstruction("xor", new Xor());

		addBuiltInSymbol("equ", new Instruction(new Equ(), new Scope(this)));
		addBuiltInSymbol("org", new Instruction(new Org(), new Scope(this)));
		addBuiltInSymbol("phase", new Instruction(new Phase(), new Scope(this)));
		addBuiltInSymbol("dephase", new Instruction(new Dephase(), new Scope(this)));
		addBuiltInSymbol("rel", new Instruction(new Rel(null), new Scope(this)));
		addBuiltInSymbol("endrel", new Instruction(new Endm(), new Scope(this)));
		addBuiltInSymbol("bank_a", new Instruction(new BankPhase(0xD000, 4096), new Scope(this)));
		addBuiltInSymbol("bank_b", new Instruction(new BankPhase(0xE010, 4080), new Scope(this)));
		addBuiltInSymbol("bank_c", new Instruction(new BankPhase(0xF000, 4096), new Scope(this)));
		addBuiltInSymbol("end_bank", new Instruction(new Dephase(), new Scope(this)));
		addBuiltInSymbol("mzf_title", new Instruction(new MzfTitle(), new Scope(this)));
		addBuiltInSymbol("mzf_load", new Instruction(new MzfLoad(), new Scope(this)));
		addBuiltInSymbol("mzf_start", new Instruction(new MzfStart(), new Scope(this)));
		addBuiltInSymbol("mzf_comments", new Instruction(new MzfComments(), new Scope(this)));
		addBuiltInSymbol("endm", new Instruction(new Endm(), new Scope(this)));
		addBuiltInSymbol("endstruct", new Instruction(new Endm(), new Scope(this)));
		addBuiltInSymbol("endp", new Instruction(new Endp(), new Scope(this)));
		addBuiltInSymbol("ends", new Instruction(new Ends(), new Scope(this)));
		addBuiltInSymbol("end", new Instruction(new End(), new Scope(this)));
		addBuiltInSymbol("endif", new Instruction(new Endif(), new Scope(this)));
		addBuiltInSymbol("else", new Instruction(new Else(), new Scope(this)));
		addBuiltInSymbol("error", new Instruction(new Error(), new Scope(this)));
		addBuiltInSymbol("warning", new Instruction(new Warning(), new Scope(this)));
	}

	private void addCpuInstruction(String mnemonic, InstructionFactory instruction) {
		cpuInstructions.add(instruction);
		addBuiltInSymbol(mnemonic, new Instruction(instruction, new Scope(this)));
	}

	boolean isCpuInstruction(InstructionFactory instruction) {
		return cpuInstructions.contains(instruction);
	}

	private void addBuiltInSymbol(String symbol, Expression value) {
		addSymbol(symbol, value);
		addSymbol(symbol.toUpperCase(), value);
	}

}