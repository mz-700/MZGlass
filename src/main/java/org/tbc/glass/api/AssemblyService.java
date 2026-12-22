package org.tbc.glass.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.tbc.glass.AssemblyException;
import org.tbc.glass.Assembler;
import org.tbc.glass.Source;
import org.tbc.glass.SourceBuilder;
import org.tbc.glass.SourceProvider;

/** Stateless, in-process assembly. Each invocation owns fresh mutable assembly state. */
public final class AssemblyService {
    public enum ErrorMode { FAIL_FAST, COLLECT_ALL }

    public AssemblyResult assemble(AssemblyRequest request) {
        return assemble(request, SourceProvider.fileSystem());
    }

    /** The fallback provider must be safe for the caller's chosen concurrency model. */
    public AssemblyResult assemble(AssemblyRequest request, SourceProvider fallback) {
        return assemble(request, fallback, Assembler.OutputType.BIN);
    }

    /** Builds BIN or MZF bytes in memory, using the same encoder as the command-line assembler.
     * MZF metadata/size failures are returned as diagnostics, with no partial output. */
    public AssemblyResult assemble(AssemblyRequest request, SourceProvider fallback, Assembler.OutputType outputType) {
        return assemble(request, fallback, outputType, 0);
    }

    /** Selects a byte for ORG gaps, independently of source data and DS fill values. */
    public AssemblyResult assemble(AssemblyRequest request, SourceProvider fallback,
                                   Assembler.OutputType outputType, int originFill) {
        return assemble(request, fallback, outputType, originFill, ErrorMode.FAIL_FAST);
    }

    /** Collects independent errors where assembly can recover. Failed builds return no object code. */
    public AssemblyResult assemble(AssemblyRequest request, SourceProvider fallback,
                                   Assembler.OutputType outputType, int originFill, ErrorMode errorMode) {
        return assemble(request, fallback, outputType, originFill, errorMode, false);
    }

    /** Includes the resolved integer symbols from the same assembly that produced the bytes. */
    public AssemblyResult assembleWithSymbols(AssemblyRequest request, SourceProvider fallback,
                                              Assembler.OutputType outputType, int originFill, ErrorMode errorMode) {
        return assemble(request, fallback, outputType, originFill, errorMode, true);
    }

    private AssemblyResult assemble(AssemblyRequest request, SourceProvider fallback,
                                    Assembler.OutputType outputType, int originFill, ErrorMode errorMode, boolean symbols) {
        if (originFill < 0 || originFill > 255)
            throw new IllegalArgumentException("ORG fill must be a byte (0..255).");
        if (java.util.Objects.requireNonNull(errorMode) == ErrorMode.COLLECT_ALL)
            return assembleCollecting(request, fallback, outputType, originFill, symbols);
        return assemble(request, fallback, outputType, originFill, false, symbols);
    }

    private AssemblyResult assembleCollecting(AssemblyRequest request, SourceProvider fallback,
                                              Assembler.OutputType outputType, int originFill, boolean symbols) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        try {
            var assembled = Assembler.assembleCollecting(request, fallback, originFill, diagnostics::add,
                    error -> diagnostics.add(Diagnostic.fromException(error, request.sourcePath())));
            if (assembled != null) {
                return result(assembled.source(), assembled.object(), outputType, diagnostics, symbols);
            }
        } catch (AssemblyException error) {
            diagnostics.add(Diagnostic.fromException(error, request.sourcePath()));
        }
        return new AssemblyResult(new byte[0], diagnostics);
    }

    /** Analyze an editing snapshot with recovery for parser errors, missing includes, and symbol registration errors.
     * Recovered snapshots get independent operand checks.
     * Clean snapshots use the regular assembler checks and return raw BIN bytes. */
    public AssemblyResult analyze(AssemblyRequest request, SourceProvider fallback) {
        return assemble(request, fallback, Assembler.OutputType.BIN, 0, true, false);
    }

    private AssemblyResult assemble(AssemblyRequest request, SourceProvider fallback,
                                    Assembler.OutputType outputType, int originFill, boolean recover, boolean symbols) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        try {
            SourceProvider inputs = SourceProvider.overlay(request.sourceOverrides(), fallback);
            SourceBuilder builder = recover
                    ? SourceBuilder.forDiagnostics(request.includePaths(), inputs, diagnostics::add, request.ignoreMzfDirectives(),
                            error -> diagnostics.add(Diagnostic.fromException(error, request.sourcePath())))
                    : new SourceBuilder(request.includePaths(), inputs, diagnostics::add, request.ignoreMzfDirectives());
            Source source = builder.parse(request.sourcePath());
            source.register();
            if (recover && diagnostics.stream().anyMatch(diagnostic -> diagnostic.severity() == Diagnostic.Severity.ERROR)) {
                builder.validateRecoveredOperands();
                return new AssemblyResult(new byte[0], diagnostics);
            }
            source.expand();
            source.resolve();
            var object = source.getObjectCode(originFill, request.ignoreConsoleInstructions());
            return result(source, object, outputType, diagnostics, symbols);
        } catch (AssemblyException error) {
            diagnostics.add(Diagnostic.fromException(error, request.sourcePath()));
            return new AssemblyResult(new byte[0], diagnostics);
        }
    }

    private static AssemblyResult result(Source source, Source.ObjectCode object, Assembler.OutputType outputType,
                                         List<Diagnostic> diagnostics, boolean symbols) {
        return new AssemblyResult(Assembler.encodeObject(source, object.bytes(), outputType), diagnostics, object.emissions(),
                symbols ? source.getScope().integerSymbols() : Map.of(),
                symbols ? source.getScope().resolvedAddressLabels() : Map.of());
    }
}
