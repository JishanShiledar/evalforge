package dev.evalforge.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.evalforge.EvalSession;
import dev.evalforge.config.EvalConfig;
import dev.evalforge.scoring.VersionScore;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/**
 * The quality gate: the gated prompt version (eval.gatedVersion) must reach every threshold.
 * If one of these fails, the prompt or model change is not good enough to release.
 */
public class QualityGateTest {

    @DataProvider
    public Object[][] metrics() {
        return new Object[][] {
                {"task recall", "gate.taskRecall", (ToDoubleFunction<VersionScore>) VersionScore::taskRecall},
                {"task precision", "gate.taskPrecision", (ToDoubleFunction<VersionScore>) VersionScore::taskPrecision},
                {"owner accuracy", "gate.ownerAccuracy", (ToDoubleFunction<VersionScore>) VersionScore::ownerAccuracy},
                {"due date accuracy", "gate.dateAccuracy", (ToDoubleFunction<VersionScore>) VersionScore::dateAccuracy},
        };
    }

    @Test(dataProvider = "metrics", description = "Gated prompt version reaches the threshold")
    public void metricReachesThreshold(String name, String thresholdKey, ToDoubleFunction<VersionScore> metric) {
        EvalConfig config = EvalSession.get().config();
        VersionScore score = EvalSession.get().score(config.gatedVersion());
        double threshold = config.getDouble(thresholdKey);

        assertThat(metric.applyAsDouble(score))
                .as("%s of %s (problems: %s)", name, score.promptVersion(), problems(score))
                .isGreaterThanOrEqualTo(threshold);
    }

    private static String problems(VersionScore score) {
        return score.cases().stream()
                .filter(c -> !c.perfect())
                .map(c -> c.caseId() + ": " + String.join(", ", c.problems()))
                .collect(Collectors.joining(" | "));
    }
}
