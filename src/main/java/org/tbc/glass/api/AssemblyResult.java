package org.tbc.glass.api;

import java.util.List;
import java.util.Map;

/** Immutable object bytes and diagnostics. The default format is raw BIN; callers may request MZF.
 * Resolved symbols are included on request. Failed assemblies expose no partial bytes or symbols. */
public record AssemblyResult(byte[] objectCode, List<Diagnostic> diagnostics, List<Emission> emissions,
                             Map<String, Integer> symbols, Map<String, Integer> addressLabels) {
    public AssemblyResult {
        objectCode = objectCode.clone();
        diagnostics = List.copyOf(diagnostics);
        emissions = List.copyOf(emissions);
        symbols = Map.copyOf(symbols);
        addressLabels = Map.copyOf(addressLabels);
    }
    public AssemblyResult(byte[] objectCode, List<Diagnostic> diagnostics, List<Emission> emissions,
                          Map<String, Integer> symbols) {
        this(objectCode, diagnostics, emissions, symbols, Map.of());
    }
    public AssemblyResult(byte[] objectCode, List<Diagnostic> diagnostics, List<Emission> emissions) {
        this(objectCode, diagnostics, emissions, Map.of());
    }
    public AssemblyResult(byte[] objectCode,List<Diagnostic> diagnostics) { this(objectCode,diagnostics,List.of()); }

    @Override public byte[] objectCode() { return objectCode.clone(); }

    public boolean succeeded() {
        return diagnostics.stream().noneMatch(diagnostic -> diagnostic.severity() == Diagnostic.Severity.ERROR);
    }
}
