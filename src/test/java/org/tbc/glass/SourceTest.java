package org.tbc.glass;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class SourceTest extends TestBase {

	@Test
	public void testNops() {
		assertArrayEquals(b(0x00, 0x00), assemble(
			" nop",
			" nop"
		));
	}

	@Test
	public void testUnknownMnemonicAfterCommentReportsActualLine() {
		Scope.SymbolNotFoundException exception = assertThrows(Scope.SymbolNotFoundException.class, () -> assemble(
			" nop",
			"; skipped comment",
			" DEFB 1"
		));
		assertEquals("DEFB", exception.getName(), "name");
		assertAssemblyExceptionSpanEquals(2, 3, 1, exception);
	}

	@Test
	public void testUnknownMnemonicAfterLabelReportsMnemonicColumn() {
		Scope.SymbolNotFoundException exception = assertThrows(Scope.SymbolNotFoundException.class, () -> assemble(
			"SCROLL_X:       DEFB 0"
		));
		assertEquals("DEFB", exception.getName(), "name");
		assertAssemblyExceptionSpanEquals(0, 1, 16, exception);
	}
	@Test
	public void testJumpSelf() {
		assertArrayEquals(b(0x00, 0xC3, 0x01, 0x00), assemble(
			" nop",
			" jp $"
		));
	}

	@Test
	public void testJumpLabelSelf() {
		assertArrayEquals(b(0x00, 0x00, 0xC3, 0x01, 0x00), assemble(
			" nop",
			"label: nop",
			" jp label"
		));
	}

	@Test
	public void testJumpLabelBackward() {
		assertArrayEquals(b(0x00, 0x00, 0xC3, 0x01, 0x00), assemble(
			" nop",
			"label: nop",
			" jp label"
		));
	}

	@Test
	public void testJumpLabelForward() {
		assertArrayEquals(b(0xC3, 0x03, 0x00), assemble(
			" jp label",
			"label:"
		));
	}

	@Test
	public void testEqu() {
		assertArrayEquals(b(0x3E, 0x10), assemble(
			" ld a,label",
			"label: equ 10H"
		));
	}

	@Test
	public void testEquRegister() {
		assertArrayEquals(b(0x78), assemble(
			" ld a,label",
			"label: equ b"
		));
	}

	@Test
	public void testEquIndirectRegister() {
		assertArrayEquals(b(0x7E), assemble(
			" ld a,label",
			"label: equ (hl)"
		));
	}

	@Test
	public void testOrg() {
		byte[] expected = new byte[0x4035];
		expected[0] = (byte)0xC3; expected[1] = 0x32; expected[2] = 0x40;
		expected[0x4033] = 0x18; expected[0x4034] = (byte)0xFD;
		assertArrayEquals(expected, assemble(
			" jp label",
			" org 4032H",
			"label:",
			" nop",
			" jr label"
		));
	}

	@Test
	public void testOrgLabel() {
		byte[] expected = new byte[0x4033];
		expected[0] = (byte)0xC3; expected[1] = 0x03;
		assertArrayEquals(expected, assemble(
			" jp label",
			"label: org 4032H",
			" nop"
		));
	}

	@Test
	public void testOrgLabelBefore() {
		byte[] expected = new byte[0x4033];
		expected[0] = (byte)0xC3; expected[1] = 0x03;
		assertArrayEquals(expected, assemble(
			" jp label",
			"label:",
			" org 4032H",
			" nop"
		));
	}

	@Test
	public void testOrgSelfAddress() {
		byte[] expected = new byte[0x105];
		expected[0] = (byte)0xC3; expected[1] = 0x04; expected[2] = 0x01;
		assertArrayEquals(expected, assemble(
			" jp label",
			" org $ + 101H",
			"label:",
			" nop"
		));
	}

	@Test
	public void testPhase() {
		assertArrayEquals(b(
				0x00,
				0x00,
				0x21, 0x00, 0x30,
				0x01, 0x02, 0x12
			), assemble(
				" org 1200H",
				" nop",
				" nop",
				" PHASE 3000H",
				"LABEL:",
				" ld hl,LABEL",
				" DEPHASE",
				"LABEL2:",
				" ld bc,LABEL2"
			)
		);
	}

	@Test
	public void testPhaseSelfAddress() {
		assertArrayEquals(b(0x21, 0x00, 0x30), assemble(
			" org 1200H",
			" phase 3000H",
			" ld hl,$",
			" dephase"
		));
	}

	@Test
	public void testPhaseSize() {
		assertArrayEquals(b(0x00, 0x00, 0x00), assemble(
			" phase 3000H,3",
			" nop",
			" nop",
			" nop",
			" dephase"
		));
	}

	@Test
	public void testPhaseSizeExceeded() {
		assertAssemblyException(3, () -> assemble(
			" phase 3000H,2",
			" nop",
			" nop",
			" nop",
			" dephase"
		));
	}

	@Test
	public void testPhaseSizeFitsAddressSpace() {
		assertArrayEquals(b(), assemble(
			" phase 0FFF0H,10H",
			" dephase"
		));
	}

	@Test
	public void testPhaseSizeExceedsAddressSpace() {
		assertAssemblyException(0, () -> assemble(
			" phase 0FFF0H,11H",
			" dephase"
		));
	}

	@Test
	public void testMemoryBankAddressAndEndBank() {
		assertArrayEquals(b(0x21, 0x00, 0xF0, 0x21, 0x00, 0x12), assemble(
			" org $1200",
			" MEMORY_BANK",
			" ld hl,$",
			" END_BANK",
			" ld hl,$"
		));
	}

	@Test
	public void testRemovedBankDirectivesAreUnknown() {
		for (String directive : List.of("bank_a", "bank_b", "bank_c", "BANK_A", "BANK_B", "BANK_C")) {
			var exception = assertThrows(Scope.SymbolNotFoundException.class, () -> assemble(" " + directive));
			assertEquals(directive, exception.getName());
		}
	}

	@Test
	public void testMemoryBankSize() {
		assertArrayEquals(b(0x00, 0x00), assemble(
			" MEMORY_BANK 2",
			" nop",
			" nop",
			" END_BANK"
		));
	}

	@Test
	public void testMemoryBankSizeExceeded() {
		assertAssemblyException(3, () -> assemble(
			" MEMORY_BANK 2",
			" nop",
			" nop",
			" nop",
			" END_BANK"
		));
	}

	@Test
	public void testMemoryBankSizeOff() {
		assertEquals(4097, assemble(
			" memory_bank size_off",
			" ds 4097",
			" end_bank"
		).length);
	}

	@Test
	public void testMemoryBankDefaultSize() {
		assertEquals(4096, assemble(
			" MEMORY_BANK",
			" ds 4096",
			" END_BANK"
		).length);
		assertAssemblyException(1, () -> assemble(
			" MEMORY_BANK",
			" ds 4097",
			" END_BANK"
		));
	}

	@Test
	public void testMemoryBankSizeExceedsAddressSpace() {
		assertAssemblyException(0, () -> assemble(
			" MEMORY_BANK 4097",
			" END_BANK"
		));
	}

	@Test
	public void testPhaseWithoutDephase() {
		assertAssemblyException(0, () -> assemble(
			" phase 3000H"
		));
	}

	@Test
	public void testDephaseWithoutPhase() {
		assertAssemblyException(0, () -> assemble(
			" dephase"
		));
	}

	@Test
	public void testRelativeJumpAssembly() {
		assertArrayEquals(b(0x18, 0x05, 0x28, 0x03, 0x10, 0x01, 0x00), assemble(
			" org 100H",
			" jr label",    // Because uninitialised labels use value 0, these
			" jr z,label",  // would be out of range if they would generate
			" djnz label",  // actual object code in the first pass.
			" nop",
			"label:"
		));
	}

	@Test
	public void testIndexDoubleAdd() {
		assertArrayEquals(b(
				0xDD, 0xA6, 0x03,
				0xDD, 0xA6, 0x05,
				0xDD, 0xA6, 0xFD,
				0xDD, 0xA6, 0xFB,
				0xDD, 0xA6, 0x06
			), assemble(
				" and (ix + 1 + 2)",
				" and (ix + 7 - 2)",
				" and (ix - 1 - 2)",
				" and (ix - 7 + 2)",
				" and (ix + 3 * 2)"
			)
		);
	}

	@Test
	public void testMacro() {
		assertArrayEquals(b(0x00, 0x00), assemble(
			"test: MACRO",
			" nop",
			" ENDM",
			" test",
			" test"
		));
	}

	@Test
	public void testMacroAddress() {
		assertArrayEquals(b(0x00, 0xC3, 0x01, 0x00, 0xC3, 0x04, 0x00), assemble(
			" nop",
			"test: MACRO",
			" jp $",
			" ENDM",
			" test",
			" test"
		));
	}

	@Test
	public void testMacroArguments() {
		assertArrayEquals(b(0x3E, 0x10, 0x3E, 0x20), assemble(
			"test: MACRO arg",
			" ld a,arg",
			" ENDM",
			" test 10H",
			" test 20H"
		));
	}

	@Test
	public void testMacroArgumentsTwo() {
		assertArrayEquals(b(0x3E, 0x30, 0x3E, 0x77), assemble(
			"test: MACRO arg1, arg2",
			" ld a,arg1 + arg2",
			" ENDM",
			" test 10H, 20H",
			" test 33H, 44H"
		));
	}

	@Test
	public void testMacroTooManyArguments() {
		assertArgumentException(2, () -> assemble(
            "test: MACRO",
            " ENDM",
            " test 10H"
) );
	}

	@Test
	public void testMacroTooFewArguments() {
		assertArgumentException(2, () -> assemble(
            "test: MACRO arg",
            " ENDM",
            " test"
) );
	}

	@Test
	public void testMacroNonIdentifierArguments() {
		assertArgumentException(0, () -> assemble(
            "test: MACRO (arg + 1)",
            " ENDM"
) );
	}

	@Test
	public void testMacroDefaultArgument() {
		assertArrayEquals(b(0x3E, 0x10, 0x3E, 0x20), assemble(
			"test: MACRO arg = 10H",
			" ld a,arg",
			" ENDM",
			" test",
			" test 20H"
		));
	}

	@Test
	public void testMacroDefaultFlagArgument() {
		assertArrayEquals(b(0xC8, 0xC0), assemble(
			"test: MACRO arg = z",
			" ret arg",
			" ENDM",
			" test",
			" test nz"
		));
	}

	@Test
	public void testMacroNoEnd() {
		assertAssemblyException(1, 1, () -> assemble(
            "test: MACRO"
) );
	}

	@Test
	public void testMacroLabels() {
		assertArrayEquals(b(0x00, 0x21, 0x04, 0x00, 0x21, 0x07, 0x00), assemble(
			" nop",
			"test: MACRO",
			" ld hl,test2",
			"test2:",
			" ENDM",
			" test",
			" test"
		));
	}

	@Test
	public void testMacroOuterScope() {
		assertArrayEquals(b(0x3E, 0x11), assemble(
			"test: MACRO arg",
			" ld a,value + arg",
			" ENDM",
			" test 1H",
			"value: equ 10H"
		));
	}

	@Test
	public void testMacroNesting() {
		assertArrayEquals(b(0x3E, 0x13, 0x3E, 0x23), assemble(
			"test: MACRO arg",
			"test: MACRO arg",
			" ld a,20H + arg + value",
			" ENDM",
			" ld a,10H + arg + value",
			" test arg",
			"value: equ 2",
			" ENDM",
			" test 1H"
		));
	}

	@Test
	public void testMacroNesting2() {
		assertArrayEquals(b(0x1E, 0x1E, 0x1E), assemble(
			"test2: MACRO ?x",
			"x: db ?x * 5",
			" ENDM",
			"test: MACRO arg", // ?x
			"x: equ arg * 2",  // ?x
			" test2 x * 3",
			" ENDM",
			" test 1H",
			" test 1H",
			" test 1H"
		));
	}

	@Test
	public void testMacroNesting3() {
		assertArrayEquals(b(0x1E, 0x02, 0x1E), assemble(
			"test2: MACRO ?x",
			"x: equ ?x * 5",
			" db x",
			" ENDM",
			"test: MACRO ?x = 1",
			"x: equ ?x * 2",
			"inner: test2 x * 3",
			" ENDM",
			"outer: test",
			" db outer.x",
			" db outer.inner.x"
		));
	}

	@Test
	public void testMacroTwiceWithLocalReferences() {
		assertArrayEquals(b(0x3E, 0x14, 0x3E, 0x23), assemble(
			"test: MACRO arg",
			" ld a,10H + arg + value",
			" test2 arg",
			"value: equ 3",
			" ENDM",
			"test2: MACRO arg",
			" ld a,20H + arg + value",
			"value: equ 2",
			" ENDM",
			" test 1H"
		));
	}

	@Test
	public void testMacroClosure() {
		assertArrayEquals(b(0x3E, 0x14, 0x3E, 0x25), assemble(
			"test: MACRO arg",
			" ld a,10H + arg + value",
			" test2 arg",
			"value: equ 3",
			" ENDM",
			"test2: MACRO arg",
			" ld a,20H + arg + value",
			" ENDM",
			"value: equ 4",
			" test 1H"
		));
	}

	@Test
	public void testMacroUnboundReference() {
		assertSymbolNotFoundException("value", 6, () -> assertArrayEquals( b( 0x3E, 0x14, 0x3E, 0x24 ), assemble(
            "test: MACRO arg",
            " ld a,10H + arg + value",
            " test2 arg",
            "value: equ 3",
            " ENDM",
            "test2: MACRO arg",
            " ld a,20H + arg + value",
            " ENDM",
            " test 1H"
) ) );
	}

	@Test
	public void testMacroLabelsDereference() {
		assertArrayEquals(b(0x11, 0x09, 0x00, 0x21, 0x06, 0x00, 0x21, 0x09, 0x00), assemble(
			" ld de,test.z.test2",
			"test: MACRO",
			" ld hl,test2",
			"test2:",
			" ENDM",
			" test",
			"test.z: test"
		));
	}

	@Test
	public void testStructDefinitionDereference() {
		assertArrayEquals(b(0x11, 0x03, 0x00), assemble(
			" ld de,test.test2",
			"test: STRUCT",
			" ld hl,test2",
			"test2:",
			" ENDSTRUCT"
		));
	}

	@Test
	public void testMacroDefinitionDereferenceNotAvailable() {
		assertSymbolNotFoundException("test.test2", 0, () -> assemble(
			" ld de,test.test2",
			"test: MACRO",
			" ld hl,test2",
			"test2:",
			" ENDM"
		));
	}

	@Test
	public void testStructDefinitionWithEquDereference() {
		assertArrayEquals(b(0x11, 0x03, 0x00), assemble(
			" ld de,test.test2",
			"test: STRUCT",
			" db 0",
			"test2: equ $ + 2",
			" ENDSTRUCT"
		));
	}

	@Disabled
	@Test
	public void testMacroDefinitionWithNonIntegerArgumentDereference() {
		assertArrayEquals(b(0x11, 0x03, 0x00), assemble(
			" ld de,test.test2",
			"test: MACRO arg1, arg2",
			" ld hl,arg1",
			"test2:",
			" ret arg2",
			" ENDM"
		));
	}

	@Test
	public void testStructDefinitionWithNonIntegerArgumentDereferenceWorkaround() {
		assertArrayEquals(b(0x11, 0x01, 0x00), assemble(
			" ld de,test.test2",
			"test: STRUCT",
			" db 0",
			"test2: equ $",
			" db 0",
			" db 0",
			" ENDSTRUCT"
		));
	}

	@Test
	public void testStructDefinitionWithInstructionBeforeDereference() {
		assertArrayEquals(b(0x11, 0x01, 0x00), assemble(
			" ld de,test.test2",
			"test: STRUCT",
			" nop",
			"test2:",
			" ENDSTRUCT"
		));
	}

	@Test
	public void testStructContextArgumentDereference() {
		assertArrayEquals(b(0x03), assemble(
			"struct1: STRUCT",
			" ld hl,0",
			"test:",
			" ENDSTRUCT",
			"macro2: MACRO ?arg",
			" db ?arg.test",
			" ENDM",
			" macro2 struct1"
		));
	}

	@Test
	public void testStructContextArgumentDereference2() {
		assertArrayEquals(b(0x3E, 0x03), assemble(
			"struct1: STRUCT",
			" ld hl,0",
			"test:",
			" ENDSTRUCT",
			"macro2: MACRO ?arg",
			" ld a,?arg.test",
			" ENDM",
			" macro2 (m1)",
			"m1: equ struct1"
		));
	}

	@Test
	public void testMacroInstructionArgument() {
		assertArrayEquals(b(0x3E, 0x10, 0xC9), assemble(
			"test: MACRO arg",
			" ld a,10H",
			" arg",
			" ENDM",
			" test ret"
		));
	}

	@Test
	public void testMacroWithUnindentedEndm() {
		assertArrayEquals(b(0xC5, 0xE1), assemble(
			"LDW: MACRO dest,src",
			" PUSH src",
			" POP dest",
			"ENDM",
			" LDW HL,BC"
		));
	}

	@Test
	public void testMacroGroupedParameter() {
		assertArrayEquals(b(0xE5, 0xD5, 0xE1, 0x7E, 0xE1), assemble(
			"LDW: MACRO dest,src",
			" PUSH src",
			" POP dest",
			" ENDM",
			"LDB: MACRO dest,(src)",
			" PUSH HL",
			" LDW HL,src",
			" LD dest,(HL)",
			" POP HL",
			" ENDM",
			" LDB A,(DE)"
		));
	}

	@Test
	public void testMacroGroupedParameterRequiresGroupedArgument() {
		assertArgumentException(10, () -> assemble(
			"LDW: MACRO dest,src",
			" PUSH src",
			" POP dest",
			" ENDM",
			"LDB: MACRO dest,(src)",
			" PUSH HL",
			" LDW HL,src",
			" LD dest,(HL)",
			" POP HL",
			" ENDM",
			" LDB A,DE"
		));
	}

	@Test
	public void testMacroIfRegisterEquals() {
		assertArrayEquals(b(0x78, 0x81), assemble(
			"ADDB: MACRO dest,src",
			" IF dest = A",
			" ERROR \"Invalid parameter\"",
			" ELSE",
			" LD A,dest",
			" ADD A,src",
			" ENDIF",
			" ENDM",
			" ADDB B,C"
		));
	}

	@Test
	public void testMacroIfRegisterEqualsError() {
		assertErrorDirectiveException("Invalid parameter", 2, () -> assemble(
			"ADDB: MACRO dest,src",
			" IF dest = A",
			" ERROR \"Invalid parameter\"",
			" ELSE",
			" LD A,dest",
			" ADD A,src",
			" ENDIF",
			" ENDM",
			" ADDB A,C"
		));
	}

	@Test
	public void testMacroIfRegisterNotEquals() {
		assertArrayEquals(b(0x00), assemble(
			"TEST: MACRO dest",
			" IF dest != A",
			" NOP",
			" ELSE",
			" HALT",
			" ENDIF",
			" ENDM",
			" TEST B"
		));
	}

	@Test
	public void testMacroInRepeat() {
		assertArrayEquals(b(0x3E, 0x30, 0x3E, 0x32), assemble(
			" REPT 2",
			"test: MACRO arg",
			" ld a,value + value2 + arg",
			"value2: equ 20H",
			" ENDM",
			" test $",
			"value: equ 10H",
			" ENDM"
		));
	}

	@Test
	public void testRept() {
		assertArrayEquals(b(0x00, 0xFF, 0x00, 0xFF, 0x00, 0xFF), assemble(
			" REPT 3",
			" nop",
			" rst 38H",
			" ENDM"
		));
	}

	@Test
	public void testReptIndirect() {
		assertArrayEquals(b(0x00, 0x00, 0x00, 0x00), assemble(
			" REPT count",
			" nop",
			" ENDM",
			"count: equ 4"
		));
	}

	@Test
	public void testReptParameter() {
		assertArrayEquals(b(0x3E, 0x00, 0x3E, 0x01, 0x3E, 0x02), assemble(
			" REPT 3, ?value",
			" ld a,?value",
			" ENDM"
		));
	}

	@Test
	public void testReptParameterStart() {
		assertArrayEquals(b(0x3E, 0x10, 0x3E, 0x11, 0x3E, 0x12), assemble(
			" REPT 3, ?value, 10H",
			" ld a,?value",
			" ENDM"
		));
	}

	@Test
	public void testReptParameterStartStep() {
		assertArrayEquals(b(0x3E, 0x10, 0x3E, 0x13, 0x3E, 0x16), assemble(
			" REPT 3, ?value, 10H, 3",
			" ld a,?value",
			" ENDM"
		));
	}

	@Test
	public void testReptWithIndex() {
		assertArrayEquals(b(0x21, 0x05, 0x00, 0x00, 0x00, 0x00), assemble(
			" ld hl,test.2",
			"test: REPT 3",
			" nop",
			"test: ENDM"
		));
	}

	@Test
	public void testReptWithLabel() {
		assertArrayEquals(b(0x21, 0x06, 0x00, 0x00, 0x00, 0x00), assemble(
			" ld hl,test.2.test",
			"test: REPT 3",
			" nop",
			"test: ENDM"
		));
	}

	@Test
	public void testReptWithLabelNoIndex() {
		assertSymbolNotFoundException("test.test", 5, () -> assemble(
            " nop",
            "test: REPT 2",
            " nop",
            "test: nop",
            " ENDM",
            " ld hl,test.test"
) );
	}

	@Test
	public void testReptNested() {
		assertArrayEquals(b(0x00, 0x01, 0x02, 0x10, 0x11, 0x12), assemble(
			" REPT 2, ?value, 0, 10H",
			" REPT 3, ?value2",
			" db ?value + ?value2",
			" ENDM",
			" ENDM"
		));
	}

	@Test
	public void testReptNoBody() {
		assertArrayEquals(b(), assemble(
			" REPT 3",
			" ENDM"
		));
	}

	@Test
	public void testReptNoCount() {
		assertArgumentException(0, () -> assemble(
            " REPT",
            " ENDM"
) );
	}

	@Test
	public void testIrp() {
		assertArrayEquals(b(0x3E, 0x10, 0xFF, 0x3E, 0x20, 0xFF, 0x3E, 0x30, 0xFF), assemble(
			" IRP ?value, 10H, 20H, 30H",
			" ld a,?value",
			" rst 38H",
			" ENDM"
		));
	}

	@Test
	public void testIrpNoValues() {
		assertArrayEquals(b(), assemble(
			" IRP ?value",
			" ld a,?value",
			" ENDM"
		));
	}

	@Test
	public void testIrpNoBody() {
		assertArrayEquals(b(), assemble(
			" IRP ?value, 1, 2, 3",
			" ENDM"
		));
	}

	@Test
	public void testIrpRegisters() {
		assertArrayEquals(b(0xC5, 0xD5, 0xE5, 0xF5), assemble(
			" IRP ?register, bc, de, hl, af",
			" push ?register",
			" ENDM"
		));
	}

	@Test
	public void testIrpNoIdentifier() {
		assertArgumentException(0, () -> assertArrayEquals( b(), assemble(
            " IRP",
            " nop",
            " ENDM"
) ) );
	}

	@Test
	public void testIrpWithIndex() {
		assertArrayEquals(b(0x21, 0x05, 0x00, 0x10, 0x20, 0x30), assemble(
			" ld hl,test.2",
			"test: IRP ?value, 10H, 20H, 30H",
			"test: db ?value",
			" ENDM"
		));
	}

	@Test
	public void testIrpWithLabel() {
		assertArrayEquals(b(0x21, 0x05, 0x00, 0x10, 0x20, 0x30), assemble(
			" ld hl,test.2.test",
			"test: IRP ?value, 10H, 20H, 30H",
			"test: db ?value",
			" ENDM"
		));
	}

	@Test
	public void testIrpWithLabelNoIndex() {
		assertSymbolNotFoundException("test.test", 5, () -> assemble(
            " nop",
            "test: IRP ?value, 10H, 20H, 30H",
            " nop",
            "test: nop",
            " ENDM",
            " ld hl,test.test"
) );
	}

	@Test
	public void testProc() {
		assertArrayEquals(b(0x21, 0x0A, 0x00, 0xC3, 0x06, 0x00, 0xFF, 0xC3, 0x0A, 0x00, 0xFF), assemble(
			" ld hl,test2.test",
			"test1: PROC",
			" jp test",
			"test: rst 38H",
			" ENDP",
			"test2: PROC",
			" jp test",
			"test: rst 38H",
			" ENDP"
		));
	}

	@Test
	public void testIf() {
		assertArrayEquals(b(0x00), assemble(
			" IF 1",
			" nop",
			" ENDIF"
		));
	}

	@Test
	public void testIfThen() {
		assertArrayEquals(b(0x00), assemble(
			" IF 1 = 1",
			" nop",
			" ELSE",
			" rst 38H",
			" ENDIF"
		));
	}

	@Test
	public void testIfThenElse() {
		assertArrayEquals(b(0xFF), assemble(
			" IF 0 > 1",
			" nop",
			" ELSE",
			" rst 38H",
			" ENDIF"
		));
	}

	@Test
	public void testIfInMacro() {
		assertArrayEquals(b(0x3E, 0x20), assemble(
			" test 10H, 20H",
			"test: MACRO ?test, ?value",
			" IF ?test = 10H",
			" ld a,?value",
			" ELSE",
			" ld b,?value",
			" ENDIF",
			" ENDM"
		));
	}

	@Test
	public void testIfInRepeat() {
		assertArrayEquals(b(0xFF, 0x00, 0xFF), assemble(
			" IRP ?test, 00H, 10H, 11H",
			" IF ?test = 10H",
			" nop",
			" ELSE",
			" rst 38H",
			" ENDIF",
			" ENDM"
		));
	}

	@Test
	public void testIfWithEqu() {
		assertArrayEquals(b(0xC3, 0x10, 0x00), assemble(
			" IF 1",
			"test: equ 10H",
			" ELSE",
			"test: equ 20H",
			" ENDIF",
			" jp test"
		));
	}

	@Test
	public void testIfWithLabel() {
		assertArrayEquals(b(0x22, 0x22, 0xC3, 0x02, 0x00), assemble(
			" IF 0",
			" db 11H",
			"test: ELSE",
			" dw 2222H",
			"test: ENDIF",
			" jp test"
		));
	}

	@Test
	public void testIfWithAddress() {
		assertArrayEquals(b(0x11, 0x22), assemble(
			" IF $ < 100H",
			" db 11H",
			" ENDIF",
			" db 22H"
		));
	}

	@Test
	public void testIfWithEquForward() {
		assertArrayEquals(b(0xC2, 0x10, 0x00), assemble(
			" jp test2,test",
			" IF 1",
			"test: equ 10H",
			"test2: equ nz",
			" ENDIF"
		));
	}

	@Test
	public void testIfSymbolNotFound() {
		assertSymbolNotFoundException("y", 4, () -> assemble(
            "x: equ y",
            " IF 0",
            "y: equ 1",
            " ENDIF",
            " jp x"
) );
	}

	@Test
	public void testIfInclude() throws IOException {
		Files.write(temporaryDirectory.resolve("testIfInclude.asm"), Arrays.asList(
			"test: IF condition",
			" ld a,a",
			" ENDIF"
		));

		assertArrayEquals(b(0x00, 0x7F, 0xC3, 0x01, 0x00), assemble(
			" nop",
			" IF $ > 100H",
			"condition: equ 0",
			" include \"testIfInclude.asm\"",
			" ELSE",
			"condition: equ 1",
			" include \"testIfInclude.asm\"",
			" ENDIF",
			" jp test"
		));
	}

	@Test
	public void testIfIncludeConstant() throws IOException {
		Files.write(temporaryDirectory.resolve("testIfIncludeConstant.asm"), Arrays.asList(
			"DEBUG: equ 1",
			" nop"
		));

		assertArrayEquals(b(0x00, 0xFF), assemble(
			" include \"testIfIncludeConstant.asm\"",
			" IF DEBUG",
			" rst 38H",
			" ENDIF"
		));
	}

	@Test
	public void testError() {
		assertErrorDirectiveException("Error directive was encountered.", 0, () -> assemble(
            " ERROR"
) );
	}

	@Test
	public void testErrorWithMessage() {
		assertErrorDirectiveException("Test", 0, () -> assemble(
            " ERROR \"Test\""
) );
	}

	@Test
	public void testAnnotationNotSupported() {
		assertArgumentException(0, () -> assemble(
            " or A 0"
) );
	}

	@Test
	public void testDsVirtual() {
		assertArrayEquals(b(0x3E, 0x86, 0x21, 0x12, 0x00), assemble(
			" ld a,86H",
			" ds VIRTUAL 10H",
			" ld hl,$"
		));
	}

	@Test
	public void testDsVirtualWithFill() {
		assertArgumentException(0, () -> assemble(
            " ds VIRTUAL 10H, 0"
) );
	}

	@Test
	public void testDsUnknownAnnotation() {
		assertArgumentException(0, () -> assemble(
            " ds UNKNOWN 10H"
) );
	}

	@Test
	public void testSection() {
		assertArrayEquals(b(0x00, 0x21, 0x07, 0x00, 0x21, 0x04, 0x00, 0x86, 0x86, 0x00, 0x11, 0x07, 0x00), assemble(
			" nop",
			"ROM: ds 8H, 86H",
			" nop",
			" SECTION ROM",
			" ld hl,label",
			" ld hl,$",
			"label: ENDS",
			" ld de,label"
		));
	}

	@Test
	public void testSectionVirtual() {
		assertArrayEquals(b(0x00, 0x00, 0x11, 0x07, 0x00), assemble(
			" nop",
			"RAM: ds VIRTUAL 8H",
			" nop",
			" SECTION RAM",
			" ld hl,label",
			" ld hl,$",
			"label: ENDS",
			" ld de,label"
		));
	}

	@Test
	public void testSectionFitsSpace() {
		assertArrayEquals(b(0x21, 0x00, 0x00), assemble(
			"ROM: ds 3H",
			" SECTION ROM",
			" ld hl,$",
			" ENDS"
		));
	}

	@Test
	public void testSectionExceedsSpace() {
		assertAssemblyException(0, () -> assemble(
            "ROM: ds 2H",
            " SECTION ROM",
            " ld hl,$",
            " ENDS"
) );
	}

	@Test
	public void testSectionIndirect() {
		assertArrayEquals(b(0x21, 0x00, 0x00), assemble(
			"ROM2: ds 3H",
			"ROM: equ ROM2",
			" SECTION ROM",
			" ld hl,$",
			" ENDS"
		));
	}

	@Test
	public void testSectionInRepeat() {
		assertArrayEquals(b(0x21, 0x00, 0x00, 0x21, 0x03, 0x00), assemble(
			" REPT 2",
			"ROM: ds 3H",
			" SECTION ROM",
			" ld hl,$",
			"label:",
			" ENDS",
			" ENDM"
		));
	}

	@Test
	public void testEndm() {
		assertAssemblyException(0, () -> assemble(
            " ENDM"
) );
	}

	@Test
	public void testEndp() {
		assertAssemblyException(0, () -> assemble(
            " ENDP"
) );
	}

	@Test
	public void testEnds() {
		assertAssemblyException(0, () -> assemble(
            " ENDS"
) );
	}

	@Test
	public void testEnd() {
		assertArrayEquals(b(), assemble(
			" END",
			"+ this is not parsed +"
		));
	}

	@Test
	public void testInclude() throws IOException {
		Files.write( temporaryDirectory.resolve("testInclude.asm"), List.of(
                " ld a,a"
                                                                           ) );

		assertArrayEquals(b(0x00, 0x7F, 0xFF), assemble(
			" nop",
			" include \"testInclude.asm\"",
			" rst 38H"
		));
	}

	@Test
	public void testIncludeLabel() throws IOException {
		Files.write( temporaryDirectory.resolve("testIncludeLabel.asm"), List.of(
                "test: ld a,a"
                                                                                ) );

		assertArrayEquals(b(0x00, 0x7F, 0xC3, 0x01, 0x00), assemble(
			" nop",
			" include \"testIncludeLabel.asm\"",
			" jp test"
		));
	}

	@Test
	public void testIncludeLabel2() throws IOException {
		Files.write( temporaryDirectory.resolve("testIncludeLabel2.asm"), List.of(
                " ld a,a"
                                                                                 ) );

		assertArrayEquals(b(0x00, 0x7F, 0xC3, 0x01, 0x00), assemble(
			" nop",
			"test: include \"testIncludeLabel2.asm\"",
			" jp test"
		));
	}

	@Test
	public void testIncludeStruct() throws IOException {
		Files.write(temporaryDirectory.resolve("testIncludeStruct.asm"), Arrays.asList(
			"test: STRUCT",
			"x: db 11H",
			"y: db 22H",
			" ENDSTRUCT"
		));

		assertArrayEquals(b(0x00, 0x01), assemble(
			" include \"testIncludeStruct.asm\"",
			" db test.x, test.y"
		));
	}

	@Test
	public void testRel() {
		assertArrayEquals(b(
			0xC3, 0x07, 0x00,
			0x01, 0x00,
			0x05, 0x00,
			0x21, 0x07, 0x00,
			0x00,
			0x11, 0x08, 0x00,
			0x00,
			0x00
		), assemble(
			" REL",
			" LD HL,label1",
			" NOP",
			" LD DE,label2",
			"label1: NOP",
			"label2: NOP",
			" ENDREL"
		));
	}

	@Test
	public void testIncludeInRepeat() throws IOException {
		Files.write( temporaryDirectory.resolve("testIncludeRept.asm"), List.of(
                "test: db test"
                                                                               ) );

		assertArrayEquals(b(0x00, 0x01, 0x02), assemble(
			" REPT 3",
			" include \"testIncludeRept.asm\"",
			" ENDM"
		));
	}

	@Test
	public void testGlobalSymbolOverride() {
		assertArrayEquals(b(0x18, 0xFE), assemble(
			"end: jr end"
		));
	}

	@TempDir
	static Path temporaryDirectory;

	public byte[] assemble(String... sourceLines) {
		SourceBuilder sourceBuilder = new SourceBuilder( Collections.singletonList( temporaryDirectory ) );
		Source source = sourceBuilder.parse(new SourceFile(String.join("\n", sourceLines)));
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		try {
			source.assemble(output);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
		return output.toByteArray();
	}

}
