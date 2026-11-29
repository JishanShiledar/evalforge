package dev.evalforge.replay;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

import com.github.tomakehurst.wiremock.WireMockServer;
import dev.evalforge.replay.RecordingStore.Recording;
import java.util.List;

/**
 * A fake NoteMind API for CI. It answers POST /api/runs with the recorded response for the
 * case, prompt version and attempt in the X-Eval-* headers, so CI never calls the real AI.
 */
public class ReplayServer {

    private final WireMockServer server = new WireMockServer(options().dynamicPort());

    public void start(List<Recording> recordings) {
        server.start();
        for (Recording recording : recordings) {
            server.stubFor(post("/api/runs")
                    .withHeader("X-Prompt-Version", equalTo(recording.promptVersion()))
                    .withHeader("X-Eval-Case", equalTo(recording.caseId()))
                    .withHeader("X-Eval-Attempt", equalTo(String.valueOf(recording.attempt())))
                    .willReturn(aResponse()
                            .withStatus(recording.status())
                            .withHeader("Content-Type", "application/json")
                            .withHeader("X-Eval-Meeting-Date", recording.meetingDate())
                            .withBody(recording.body())));
        }
        // Anything without a recording gets a clear error instead of WireMock's default 404 page.
        server.stubFor(post("/api/runs").atPriority(10)
                .willReturn(aResponse().withStatus(404)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"error\":{\"code\":\"NO_RECORDING\",\"message\":\"No recording for this case\"}}")));
    }

    public String baseUrl() {
        return server.baseUrl();
    }

    public void stop() {
        if (server.isRunning()) {
            server.stop();
        }
    }
}
