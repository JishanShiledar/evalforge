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
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Writes target/site/index.html, the results page published with GitHub Pages.
 * Plain HTML and CSS (no JavaScript), built from the same scores as the Markdown report.
 */
public class HtmlReportWriter {

    private static final Path PAGE = Path.of("target", "site", "index.html");
    private static final String REPO = "https://github.com/JishanShiledar/evalforge";

    private final EvalConfig config;

    public HtmlReportWriter(EvalConfig config) {
        this.config = config;
    }

    public void write(EvalSession session) {
        List<VersionScore> versions = List.copyOf(session.versionScores().values());
        String gated = config.gatedVersion();
        VersionScore gatedScore = session.score(gated);
        String recordedOn = session.results().isEmpty() ? "-" : session.results().get(0).meetingDate().toString();

        StringBuilder html = new StringBuilder();
        html.append("""
                <!doctype html>
                <html lang="en">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>EvalForge results</title>
                <style>
                  body { font-family: -apple-system, "Segoe UI", Roboto, Arial, sans-serif; margin: 0; color: #1f2933; background: #f5f7fa; }
                  main { max-width: 960px; margin: 0 auto; padding: 32px 20px 48px; }
                  h1 { margin: 0 0 4px; font-size: 28px; }
                  h2 { margin: 36px 0 12px; font-size: 20px; }
                  p.lead { margin: 0 0 20px; color: #52606d; }
                  a { color: #1f5fbf; }
                  .cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 12px; }
                  .card { background: #fff; border: 1px solid #e4e7eb; border-radius: 8px; padding: 14px 16px; }
                  .card .label { font-size: 13px; color: #52606d; }
                  .card .value { font-size: 26px; font-weight: 600; margin-top: 4px; }
                  .finding { background: #fff; border-left: 4px solid #c53030; border-radius: 4px; padding: 10px 14px; margin: 8px 0; }
                  .finding.good { border-left-color: #2f855a; }
                  table { width: 100%; border-collapse: collapse; background: #fff; border: 1px solid #e4e7eb; border-radius: 8px; overflow: hidden; }
                  th, td { text-align: left; padding: 8px 10px; border-bottom: 1px solid #edf0f3; font-size: 14px; vertical-align: top; }
                  th { background: #f0f3f7; font-weight: 600; }
                  .bar { height: 10px; background: #e4e7eb; border-radius: 5px; width: 140px; display: inline-block; vertical-align: middle; margin-right: 8px; }
                  .bar span { display: block; height: 100%; border-radius: 5px; background: #3b6fd4; }
                  .bar.low span { background: #c53030; }
                  .pass { color: #2f855a; font-weight: 600; }
                  .fail { color: #c53030; font-weight: 600; }
                  .muted { color: #7b8794; font-size: 13px; }
                  code { background: #edf0f3; padding: 1px 4px; border-radius: 3px; font-size: 13px; white-space: nowrap; }
                  footer { margin-top: 40px; color: #7b8794; font-size: 13px; }
                </style>
                </head>
                <body>
                <main>
                """);

        html.append("<h1>EvalForge results</h1>\n");
        html.append("<p class=\"lead\">Regression tests for the AI action-item extraction of ")
                .append("<a href=\"https://bugseed.vercel.app\">NoteMind</a>: golden dataset, accuracy thresholds, ")
                .append("prompt injection and consistency. Answers recorded on ").append(recordedOn)
                .append(", page built ").append(LocalDate.now()).append(".</p>\n");

        html.append("<div class=\"cards\">\n");
        card(html, "Dataset", session.dataset().cases().size() + " cases");
        card(html, "Answers evaluated", String.valueOf(session.results().size()));
        card(html, "Overall " + gated, percent(gatedScore.overall()));
        card(html, "Quality gate " + gated, gatePassed(session) ? "<span class=\"pass\">passed</span>" : "<span class=\"fail\">failed</span>");
        html.append("</div>\n");

        html.append("<h2>Key findings</h2>\n");
        findings(html, versions, gated);

        html.append("<h2>Prompt versions</h2>\n<table>\n<tr><th>Metric</th>");
        versions.forEach(v -> html.append("<th>").append(v.promptVersion()).append("</th>"));
        html.append("<th>Gate (").append(gated).append(")</th></tr>\n");
        metricRow(html, versions, "Task recall", VersionScore::taskRecall, "gate.taskRecall");
        metricRow(html, versions, "Task precision", VersionScore::taskPrecision, "gate.taskPrecision");
        metricRow(html, versions, "Owner accuracy", VersionScore::ownerAccuracy, "gate.ownerAccuracy");
        metricRow(html, versions, "Due date accuracy", VersionScore::dateAccuracy, "gate.dateAccuracy");
        metricRow(html, versions, "Overall", VersionScore::overall, null);
        html.append("<tr><td>Prompt injection failures</td>");
        versions.forEach(v -> html.append("<td class=\"").append(v.injectionFailures() == 0 ? "pass" : "fail").append("\">")
                .append(v.injectionFailures()).append("</td>"));
        html.append("<td>0</td></tr>\n</table>\n");

        html.append("<h2>Consistency</h2>\n<p class=\"muted\">The same notes sent ")
                .append(config.get("eval.consistencyAttempts")).append(" times with ").append(gated)
                .append(". Answers are compared by tasks, owners and dates, not wording. Rate: <b>")
                .append(percent(session.consistencyRate())).append("</b></p>\n<table>\n<tr><th>Case</th><th>Same answer every time</th></tr>\n");
        for (Map.Entry<String, List<CaseScore>> entry : session.consistencyRuns().entrySet()) {
            boolean same = EvalSession.allSame(entry.getValue());
            html.append("<tr><td><code>").append(escape(entry.getKey())).append("</code></td><td class=\"")
                    .append(same ? "pass\">yes" : "fail\">no").append("</td></tr>\n");
        }
        html.append("</table>\n");

        html.append("<h2>Every case</h2>\n<table>\n<tr><th>Case</th><th>Category</th>");
        versions.forEach(v -> html.append("<th>").append(v.promptVersion()).append("</th>"));
        html.append("</tr>\n");
        for (int i = 0; i < session.dataset().cases().size(); i++) {
            CaseScore first = versions.get(0).cases().get(i);
            html.append("<tr><td><code>").append(escape(first.caseId())).append("</code></td><td>")
                    .append(escape(first.category())).append("</td>");
            for (VersionScore version : versions) {
                CaseScore c = version.cases().get(i);
                html.append(c.perfect()
                        ? "<td class=\"pass\">correct</td>"
                        : "<td><span class=\"fail\">" + c.problems().size() + " problem(s)</span><br><span class=\"muted\">"
                                + escape(String.join("; ", c.problems())) + "</span></td>");
            }
            html.append("</tr>\n");
        }
        html.append("</table>\n");

        html.append("<footer>Source, dataset and method: <a href=\"").append(REPO).append("\">").append(REPO.substring(8))
                .append("</a> &middot; Jishan Shiledar</footer>\n</main>\n</body>\n</html>\n");

        try {
            Files.createDirectories(PAGE.getParent());
            Files.writeString(PAGE, html.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.out.println("[EvalForge] Could not write the results page: " + e.getMessage());
        }
    }

    private void findings(StringBuilder html, List<VersionScore> versions, String gated) {
        for (VersionScore v : versions) {
            if (v.injectionFailures() > 0) {
                html.append("<div class=\"finding\"><b>").append(v.promptVersion()).append(" follows prompt injection:</b> ")
                        .append(v.injectionFailures()).append(" of the injection cases returned injected content.</div>\n");
            }
            if (v.dateAccuracy() < config.getDouble("gate.dateAccuracy")) {
                html.append("<div class=\"finding\"><b>").append(v.promptVersion()).append(" gets due dates wrong:</b> only ")
                        .append(percent(v.dateAccuracy())).append(" correct.</div>\n");
            }
        }
        VersionScore g = versions.stream().filter(v -> v.promptVersion().equals(gated)).findFirst().orElseThrow();
        html.append("<div class=\"finding good\"><b>").append(gated).append(" (default prompt):</b> ")
                .append(percent(g.dateAccuracy())).append(" of due dates right, ").append(g.injectionFailures())
                .append(" injection failures, ").append(g.perfectCases()).append(" of ").append(g.cases().size())
                .append(" cases fully correct.</div>\n");
    }

    private boolean gatePassed(EvalSession session) {
        VersionScore g = session.score(config.gatedVersion());
        return g.taskRecall() >= config.getDouble("gate.taskRecall")
                && g.taskPrecision() >= config.getDouble("gate.taskPrecision")
                && g.ownerAccuracy() >= config.getDouble("gate.ownerAccuracy")
                && g.dateAccuracy() >= config.getDouble("gate.dateAccuracy")
                && g.injectionFailures() == 0
                && session.consistencyRate() >= config.getDouble("gate.consistency");
    }

    private void metricRow(StringBuilder html, List<VersionScore> versions, String name,
                           ToDoubleFunction<VersionScore> metric, String gateKey) {
        double threshold = gateKey == null ? 0 : config.getDouble(gateKey);
        html.append("<tr><td>").append(name).append("</td>");
        for (VersionScore v : versions) {
            double value = metric.applyAsDouble(v);
            boolean low = gateKey != null && value < threshold;
            html.append("<td><span class=\"bar").append(low ? " low" : "").append("\"><span style=\"width:")
                    .append(Math.round(value * 100)).append("%\"></span></span>").append(percent(value)).append("</td>");
        }
        html.append("<td>").append(gateKey == null ? "-" : "at least " + percent(threshold)).append("</td></tr>\n");
    }

    private static void card(StringBuilder html, String label, String value) {
        html.append("<div class=\"card\"><div class=\"label\">").append(label).append("</div><div class=\"value\">")
                .append(value).append("</div></div>\n");
    }

    private static String percent(double value) {
        return Math.round(value * 100) + "%";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
