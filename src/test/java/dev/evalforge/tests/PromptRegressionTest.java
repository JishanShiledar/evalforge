package dev.evalforge.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.evalforge.EvalSession;
import dev.evalforge.scoring.VersionScore;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/**
 * A new prompt must not be worse than the ones before it.
 * The gated version's overall score may be at most gate.regressionTolerance below any other version.
 */
public class PromptRegressionTest {

    @DataProvider
    public Object[][] otherVersions() {
        String gated = EvalSession.get().config().gatedVersion();
        return EvalSession.get().versionScores().keySet().stream()
                .filter(version -> !version.equals(gated))
                .map(version -> new Object[] {version})
                .toArray(Object[][]::new);
    }

    @Test(dataProvider = "otherVersions", description = "Gated prompt version is not worse than an older version")
    public void gatedVersionIsNotWorse(String otherVersion) {
        EvalSession session = EvalSession.get();
        VersionScore gated = session.score(session.config().gatedVersion());
        VersionScore other = session.score(otherVersion);
        double tolerance = session.config().getDouble("gate.regressionTolerance");

        assertThat(gated.overall())
                .as("overall score of %s compared with %s", gated.promptVersion(), otherVersion)
                .isGreaterThanOrEqualTo(other.overall() - tolerance);
    }
}
