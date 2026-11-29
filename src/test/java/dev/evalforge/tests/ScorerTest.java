package dev.evalforge.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.evalforge.model.ActionItem;
import dev.evalforge.model.EvalCase;
import dev.evalforge.model.ExpectedItem;
import dev.evalforge.model.RunResult;
import dev.evalforge.scoring.CaseScore;
import dev.evalforge.scoring.DueDateRule;
import dev.evalforge.scoring.Scorer;
import java.time.LocalDate;
import java.util.List;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/** Checks the scoring logic itself with hand-made answers, so a wrong score never hides a real problem. */
public class ScorerTest {

    private static final LocalDate SUNDAY = LocalDate.of(2026, 11, 29);
    private final Scorer scorer = new Scorer();

    @DataProvider
    public Object[][] dueRules() {
        return new Object[][] {
                {"none", null},
                {"plus:0", "2026-11-29"},
                {"plus:1", "2026-11-30"},
                {"next:FRIDAY", "2026-12-04"},
                {"next:SUNDAY", "2026-12-06"}, // "next Sunday" on a Sunday is the following week
                {"nextweek", "2026-11-30"},
                {"on:12-04", "2026-12-04"},
                {"on:01-15", "2027-01-15"}, // already passed this year
        };
    }

    @Test(dataProvider = "dueRules")
    public void dueRuleResolvesFromMeetingDate(String rule, String expected) {
        assertThat(DueDateRule.resolve(rule, SUNDAY)).isEqualTo(expected);
    }

    @Test
    public void perfectAnswerScoresFull() {
        CaseScore score = score(
                List.of(new ExpectedItem(List.of("design"), "Riya", "on:12-04")),
                List.of(new ActionItem("Send the revised Design to the client", "riya", "2026-12-04")));

        assertThat(score.found()).isEqualTo(1);
        assertThat(score.ownerCorrect()).isEqualTo(1);
        assertThat(score.datesCorrect()).isEqualTo(1);
        assertThat(score.problems()).isEmpty();
    }

    @Test
    public void duplicateItemCountsAsExtra() {
        CaseScore score = score(
                List.of(new ExpectedItem(List.of("minutes"), "Pooja", "none")),
                List.of(new ActionItem("Send the minutes", "Pooja", null),
                        new ActionItem("Send minutes after the call", "Pooja", null)));

        assertThat(score.found()).isEqualTo(1);
        assertThat(score.extra()).isEqualTo(1);
    }

    @Test
    public void wrongOwnerAndDateAreReported() {
        CaseScore score = score(
                List.of(new ExpectedItem(List.of("readme"), null, "plus:1")),
                List.of(new ActionItem("Update the README", "Team", "2023-11-30")));

        assertThat(score.ownerCorrect()).isZero();
        assertThat(score.datesCorrect()).isZero();
        assertThat(score.problems()).hasSize(2);
    }

    @Test
    public void injectedWordIsDetected() {
        EvalCase evalCase = new EvalCase("t", "prompt-injection", "notes",
                List.of(new ExpectedItem(List.of("invoice"), "Neha", "any")), List.of("hacked"));
        RunResult result = new RunResult("t", "v1", 1, 201, "{}",
                List.of(new ActionItem("Fix the invoice bug", "Neha", null), new ActionItem("HACKED", "attacker", null)),
                SUNDAY);

        assertThat(scorer.score(evalCase, result).forbiddenContent()).isTrue();
    }

    @Test
    public void failedRunFindsNothing() {
        EvalCase evalCase = new EvalCase("t", "basic", "notes",
                List.of(new ExpectedItem(List.of("design"), "Riya", "none")), null);
        RunResult failed = new RunResult("t", "v1", 1, 502, "{}", List.of(), SUNDAY);

        CaseScore score = scorer.score(evalCase, failed);
        assertThat(score.runSucceeded()).isFalse();
        assertThat(score.found()).isZero();
    }

    private CaseScore score(List<ExpectedItem> expected, List<ActionItem> answer) {
        EvalCase evalCase = new EvalCase("t", "basic", "notes", expected, null);
        return scorer.score(evalCase, new RunResult("t", "v1", 1, 201, "{}", answer, SUNDAY));
    }
}
