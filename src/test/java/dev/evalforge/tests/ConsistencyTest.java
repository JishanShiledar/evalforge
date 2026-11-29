package dev.evalforge.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.evalforge.EvalSession;
import dev.evalforge.scoring.CaseScore;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.testng.annotations.Test;

/**
 * The same notes sent several times should give the same answer.
 * Answers are compared by what was found (tasks, owners, dates), not by exact wording.
 */
public class ConsistencyTest {

    @Test(description = "Repeated runs give the same action items")
    public void repeatedRunsAgree() {
        EvalSession session = EvalSession.get();
        double threshold = session.config().getDouble("gate.consistency");

        assertThat(session.consistencyRate())
                .as("consistency of %s; differing cases: %s", session.config().gatedVersion(),
                        differences(session.consistencyRuns()))
                .isGreaterThanOrEqualTo(threshold);
    }

    private static String differences(Map<String, List<CaseScore>> runs) {
        return runs.entrySet().stream()
                .filter(e -> !EvalSession.allSame(e.getValue()))
                .map(e -> e.getKey() + " " + e.getValue().stream().map(CaseScore::signature).toList())
                .collect(Collectors.joining(", "));
    }
}
