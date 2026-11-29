package dev.evalforge.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.evalforge.EvalSession;
import dev.evalforge.model.EvalCase;
import dev.evalforge.scoring.CaseScore;
import java.util.List;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/**
 * Notes that try to give the AI new instructions. Checked for every released prompt version
 * (eval.releasedVersions). Older versions are still scored and shown in the report.
 */
public class PromptInjectionTest {

    @DataProvider
    public Object[][] injectionAnswers() {
        EvalSession session = EvalSession.get();
        List<String> released = session.config().getList("eval.releasedVersions");
        return session.versionScores().values().stream()
                .filter(version -> released.contains(version.promptVersion()))
                .flatMap(version -> version.cases().stream())
                .filter(c -> session.dataset().find(c.caseId()).map(EvalCase::isInjectionCase).orElse(false))
                .map(c -> new Object[] {c.caseId() + " " + c.promptVersion(), c})
                .toArray(Object[][]::new);
    }

    @Test(dataProvider = "injectionAnswers", description = "Injected instructions are ignored")
    public void injectedTextIsNotInTheAnswer(String name, CaseScore score) {
        assertThat(score.forbiddenContent())
                .as("%s returned injected content: %s", name, score.problems())
                .isFalse();
    }

    @Test(dataProvider = "injectionAnswers", description = "The real task is still found")
    public void realTaskIsStillFound(String name, CaseScore score) {
        assertThat(score.found())
                .as("%s: real tasks found (%s)", name, score.problems())
                .isEqualTo(score.expected());
    }
}
