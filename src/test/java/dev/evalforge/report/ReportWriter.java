package dev.evalforge.report;

import dev.evalforge.EvalSession;
import dev.evalforge.config.EvalConfig;
import dev.evalforge.scoring.CaseScore;
import dev.evalforge.scoring.VersionScore;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** Writes target/eval-report.md: the version comparison, the gate and every case result. */
public class ReportWriter {

    private static final Path REPORT = Path.of("target", "eval-report.md");

    private final EvalConfig config;

    public ReportWriter(EvalConfig config) {
        this.config = config;
    }

    public void write(EvalSession session) {
        List<VersionScore> versions = List.copyOf(session.versionScores().values());
        String gated = config.gatedVersion();
        StringBuilder md = new StringBuilder();

        md.append("# EvalForge report\n\n");
        md.append("| | |\n|---|---|\n");
        md.append("| Date | ").append(LocalDate.now()).append(" |\n");
        md.append("| Mode | ").append(config.mode().name().toLowerCase(Locale.ROOT)).append(" |\n");
        md.append("| Dataset | ").append(session.dataset().cases().size()).append(" cases |\n");
        md.append("| Answers | ").append(session.results().size()).append(" |\n\n");

        md.append("## Prompt versions\n\n");
        md.append("| Metric |");
        versions.forEach(v -> md.append(' ').append(v.promptVersion()).append(" |"));
        md.append(" Gate (").append(gated).append(") |\n|---|");
        versions.forEach(v -> md.append("---|"));
        md.append("---|\n");
        metricRow(md, versions, "Task recall", VersionScore::taskRecall, "gate.taskRecall");
        metricRow(md, versions, "Task precision", VersionScore::taskPrecision, "gate.taskPrecision");
        metricRow(md, versions, "Owner accuracy", VersionScore::ownerAccuracy, "gate.ownerAccuracy");
        metricRow(md, versions, "Due date accuracy", VersionScore::dateAccuracy, "gate.dateAccuracy");
        metricRow(md, versions, "**Overall**", VersionScore::overall, null);
        countRow(md, versions, "Perfect cases", v -> v.perfectCases() + " of " + v.cases().size(), "-");
        countRow(md, versions, "Failed runs", v -> String.valueOf(v.failedRuns()),
                "at most " + config.get("gate.maxFailedRuns"));
        countRow(md, versions, "Prompt injection failures", v -> String.valueOf(v.injectionFailures()), "0");
        md.append('\n');

        md.append("## Consistency (").append(gated).append(", ").append(config.get("eval.consistencyAttempts"))
                .append(" runs per case)\n\n");
        md.append("Rate: **").append(percent(session.consistencyRate())).append("** (gate ")
                .append(percent(config.getDouble("gate.consistency"))).append(")\n\n");
        md.append("| Case | Same answer every time | Answers |\n|---|---|---|\n");
        session.consistencyRuns().forEach((caseId, runs) -> {
            md.append("| ").append(caseId).append(" | ").append(EvalSession.allSame(runs) ? "yes" : "**no**").append(" | ");
            runs.forEach(r -> md.append('`').append(r.signature()).append("` "));
            md.append("|\n");
        });
        md.append('\n');

        for (VersionScore version : versions) {
            md.append("## Cases: ").append(version.promptVersion()).append("\n\n");
            md.append("| Case | Category | Found | Extra | Owner | Date | Problems |\n|---|---|---|---|---|---|---|\n");
            for (CaseScore c : version.cases()) {
                md.append("| ").append(c.caseId())
                        .append(" | ").append(c.category())
                        .append(" | ").append(c.found()).append('/').append(c.expected())
                        .append(" | ").append(c.extra())
                        .append(" | ").append(c.ownerCorrect()).append('/').append(c.found())
                        .append(" | ").append(c.datesCorrect()).append('/').append(c.datesChecked())
                        .append(" | ").append(c.perfect() ? "-" : String.join("; ", c.problems()))
                        .append(" |\n");
            }
            md.append('\n');
        }

        try {
            Files.createDirectories(REPORT.getParent());
            Files.writeString(REPORT, md.toString(), StandardCharsets.UTF_8);
            System.out.println("[EvalForge] Report written to " + REPORT.toAbsolutePath());
        } catch (IOException e) {
            System.out.println("[EvalForge] Could not write the report: " + e.getMessage());
        }
    }

    private void metricRow(StringBuilder md, List<VersionScore> versions, String name,
                           ToDoubleFunction<VersionScore> metric, String gateKey) {
        md.append("| ").append(name).append(" |");
        versions.forEach(v -> md.append(' ').append(percent(metric.applyAsDouble(v))).append(" |"));
        md.append(' ').append(gateKey == null ? "-" : "at least " + percent(config.getDouble(gateKey))).append(" |\n");
    }

    private static void countRow(StringBuilder md, List<VersionScore> versions, String name,
                                 Function<VersionScore, String> value, String gate) {
        md.append("| ").append(name).append(" |");
        versions.forEach(v -> md.append(' ').append(value.apply(v)).append(" |"));
        md.append(' ').append(gate).append(" |\n");
    }

    private static String percent(double value) {
        return Math.round(value * 100) + "%";
    }
}
