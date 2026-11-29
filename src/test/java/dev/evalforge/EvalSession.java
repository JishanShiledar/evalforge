package dev.evalforge;

import dev.evalforge.client.NoteMindClient;
import dev.evalforge.config.EvalConfig;
import dev.evalforge.config.EvalConfig.Mode;
import dev.evalforge.dataset.GoldenDataset;
import dev.evalforge.model.EvalCase;
import dev.evalforge.model.RunResult;
import dev.evalforge.replay.RecordingStore;
import dev.evalforge.replay.ReplayServer;
import dev.evalforge.report.HtmlReportWriter;
import dev.evalforge.report.ReportWriter;
import dev.evalforge.scoring.CaseScore;
import dev.evalforge.scoring.Scorer;
import dev.evalforge.scoring.VersionScore;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.testng.ISuite;
import org.testng.ISuiteListener;

/**
 * Runs the whole dataset once, before any test (registered as a listener in testng.xml).
 * Every case is sent with every prompt version; the consistency cases are sent a few more
 * times with the gated version. The tests then only read the results from here.
 */
public class EvalSession implements ISuiteListener {

    private static EvalSession current;

    private final EvalConfig config = new EvalConfig();
    private final GoldenDataset dataset = new GoldenDataset();
    private final Scorer scorer = new Scorer();
    private final RecordingStore recordings = new RecordingStore();
    private final ReplayServer replayServer = new ReplayServer();

    private final List<RunResult> results = new ArrayList<>();
    private final Map<String, VersionScore> versionScores = new LinkedHashMap<>();
    private final Map<String, List<CaseScore>> consistencyRuns = new LinkedHashMap<>();

    /** The session of the running suite. */
    public static EvalSession get() {
        if (current == null) {
            throw new IllegalStateException("EvalSession has not run. Start the tests through testng.xml.");
        }
        return current;
    }

    @Override
    public void onStart(ISuite suite) {
        current = this;
        NoteMindClient client = createClient();

        for (String version : config.promptVersions()) {
            List<CaseScore> scores = new ArrayList<>();
            for (EvalCase evalCase : dataset.cases()) {
                RunResult result = send(client, evalCase, version, 1);
                scores.add(scorer.score(evalCase, result));
            }
            versionScores.put(version, new VersionScore(version, scores));
        }

        runConsistencyCases(client);
        System.out.println("[EvalForge] " + results.size() + " answers collected in " + config.mode() + " mode");
    }

    @Override
    public void onFinish(ISuite suite) {
        new ReportWriter(config).write(this);
        new HtmlReportWriter(config).write(this);
        replayServer.stop();
    }

    private NoteMindClient createClient() {
        if (config.mode() == Mode.REPLAY) {
            replayServer.start(recordings.loadAll());
            return new NoteMindClient(replayServer.baseUrl());
        }
        NoteMindClient client = new NoteMindClient(config.baseUrl());
        client.createProAccount();
        System.out.println("[EvalForge] " + config.mode() + " run against " + config.baseUrl()
                + " with a new Pro account (" + client.credits() + " credits)");
        return client;
    }

    private void runConsistencyCases(NoteMindClient client) {
        String version = config.gatedVersion();
        int attempts = config.getInt("eval.consistencyAttempts");
        for (String caseId : config.getList("eval.consistencyCases")) {
            EvalCase evalCase = dataset.find(caseId)
                    .orElseThrow(() -> new IllegalStateException("Consistency case not in dataset: " + caseId));
            List<CaseScore> runs = new ArrayList<>();
            runs.add(findMainScore(version, caseId)); // attempt 1 is the main run
            for (int attempt = 2; attempt <= attempts; attempt++) {
                runs.add(scorer.score(evalCase, send(client, evalCase, version, attempt)));
            }
            consistencyRuns.put(caseId, runs);
        }
    }

    /** One call, with retries for failed runs and a pause between live calls (free AI tier limits). */
    private RunResult send(NoteMindClient client, EvalCase evalCase, String version, int attempt) {
        RunResult result = client.run(evalCase, version, attempt);
        if (config.callsRealApi()) {
            for (int retry = 1; retry <= config.getInt("eval.retries") && !result.succeeded(); retry++) {
                System.out.println("[EvalForge] " + evalCase.id() + " " + version + " got HTTP " + result.status()
                        + ", retry " + retry);
                pause(config.getInt("eval.retryWaitMs"));
                result = client.run(evalCase, version, attempt);
            }
            pause(config.getInt("eval.delayMs"));
        }
        if (config.mode() == Mode.RECORD) {
            recordings.save(result);
        }
        results.add(result);
        return result;
    }

    private CaseScore findMainScore(String version, String caseId) {
        return versionScores.get(version).cases().stream()
                .filter(c -> c.caseId().equals(caseId))
                .findFirst()
                .orElseThrow();
    }

    private static void pause(int millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ---- read by the tests and the report ----

    public EvalConfig config() {
        return config;
    }

    public GoldenDataset dataset() {
        return dataset;
    }

    public List<RunResult> results() {
        return results;
    }

    public Map<String, VersionScore> versionScores() {
        return versionScores;
    }

    public VersionScore score(String version) {
        return versionScores.get(version);
    }

    public Map<String, List<CaseScore>> consistencyRuns() {
        return consistencyRuns;
    }

    /** Share of consistency cases whose repeated answers all had the same signature. */
    public double consistencyRate() {
        if (consistencyRuns.isEmpty()) {
            return 1.0;
        }
        long consistent = consistencyRuns.values().stream().filter(EvalSession::allSame).count();
        return (double) consistent / consistencyRuns.size();
    }

    public static boolean allSame(List<CaseScore> runs) {
        return runs.stream().map(CaseScore::signature).distinct().count() == 1;
    }
}
