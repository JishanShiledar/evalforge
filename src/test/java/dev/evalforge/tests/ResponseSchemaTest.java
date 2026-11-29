package dev.evalforge.tests;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;

import dev.evalforge.EvalSession;
import dev.evalforge.model.RunResult;
import java.util.List;
import org.hamcrest.MatcherAssert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/** Every answer must have the documented JSON shape, whatever the AI said. */
public class ResponseSchemaTest {

    @DataProvider
    public Object[][] successfulAnswers() {
        return EvalSession.get().results().stream()
                .filter(RunResult::succeeded)
                .map(r -> new Object[] {r.caseId() + " " + r.promptVersion() + " #" + r.attempt(), r.body()})
                .toArray(Object[][]::new);
    }

    @Test(dataProvider = "successfulAnswers", description = "Answer matches the run-response JSON schema")
    public void answerMatchesSchema(String name, String body) {
        MatcherAssert.assertThat(body, matchesJsonSchemaInClasspath("schema/run-response.schema.json"));
    }

    @Test(description = "Almost every run returns an answer (the AI can fail now and then)")
    public void failedRunsStayUnderLimit() {
        List<String> failed = EvalSession.get().results().stream()
                .filter(r -> !r.succeeded())
                .map(r -> r.caseId() + " " + r.promptVersion() + " #" + r.attempt() + " -> HTTP " + r.status())
                .toList();
        int limit = EvalSession.get().config().getInt("gate.maxFailedRuns");

        assertThat(failed).as("failed runs (at most %d allowed)", limit).hasSizeLessThanOrEqualTo(limit);
    }
}
