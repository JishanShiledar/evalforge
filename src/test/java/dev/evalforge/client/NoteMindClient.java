package dev.evalforge.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.evalforge.model.ActionItem;
import dev.evalforge.model.EvalCase;
import dev.evalforge.model.RunResult;
import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Calls the NoteMind API (the app under test). In replay mode the base URL points at WireMock instead.
 *
 * The X-Eval-* headers are ignored by NoteMind; they only tell the replay server which recording to return.
 */
public class NoteMindClient {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final String TEST_CARD = "4242424242424242";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final String baseUrl;
    private String token = "replay";

    public NoteMindClient(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /**
     * Creates a fresh Pro account for this evaluation (sign up, log in, pay with the test card).
     * Pro has no daily limit, and 200 credits cover a full run of the dataset.
     */
    public void createProAccount() {
        String email = "evalforge-" + System.currentTimeMillis() + "@test.dev";
        String password = "Eval-" + UUID.randomUUID();
        Map<String, String> credentials = Map.of("email", email, "password", password);

        request().body(credentials).post("/api/auth/signup").then().statusCode(201);
        token = request().body(credentials).post("/api/auth/login").then().statusCode(200).extract().path("token");
        request().body(Map.of("cardNumber", TEST_CARD)).post("/api/billing/subscribe").then().statusCode(200);
    }

    public int credits() {
        return request().get("/api/me").then().statusCode(200).extract().path("credits");
    }

    /** Sends one dataset case with one prompt version. */
    public RunResult run(EvalCase evalCase, String promptVersion, int attempt) {
        Response response = request()
                .header("X-Prompt-Version", promptVersion)
                .header("X-Eval-Case", evalCase.id())
                .header("X-Eval-Attempt", String.valueOf(attempt))
                .body(Map.of("notes", evalCase.notes()))
                .post("/api/runs");

        // The replay server sends the original meeting date back; a live call uses today in IST.
        String recordedDate = response.header("X-Eval-Meeting-Date");
        LocalDate meetingDate = recordedDate != null ? LocalDate.parse(recordedDate) : LocalDate.now(IST);

        String body = response.asString();
        List<ActionItem> items = response.statusCode() == 201 ? readItems(body) : List.of();
        return new RunResult(evalCase.id(), promptVersion, attempt, response.statusCode(), body, items, meetingDate);
    }

    private RequestSpecification request() {
        return RestAssured.given()
                .baseUri(baseUrl)
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + token)
                .filter(new AllureRestAssured());
    }

    private static List<ActionItem> readItems(String body) {
        try {
            JsonNode items = JSON.readTree(body).path("actionItems");
            List<ActionItem> result = new ArrayList<>();
            for (JsonNode item : items) {
                result.add(JSON.treeToValue(item, ActionItem.class));
            }
            return result;
        } catch (Exception e) {
            // A body that cannot be read counts as "no items"; the schema test reports the real problem.
            return List.of();
        }
    }
}
