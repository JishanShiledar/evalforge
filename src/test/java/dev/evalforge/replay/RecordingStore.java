package dev.evalforge.replay;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.evalforge.model.RunResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Saves and loads recorded API answers.
 * One file per call: src/test/resources/recordings/{promptVersion}/{caseId}-{attempt}.json
 */
public class RecordingStore {

    public static final Path FOLDER = Path.of("src", "test", "resources", "recordings");

    private final ObjectMapper json = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    /** One saved call, as stored on disk. */
    public record Recording(String caseId, String promptVersion, int attempt, String meetingDate, int status, String body) {
    }

    public void save(RunResult result) {
        ObjectNode file = json.createObjectNode();
        file.put("caseId", result.caseId());
        file.put("promptVersion", result.promptVersion());
        file.put("attempt", result.attempt());
        file.put("meetingDate", result.meetingDate().toString());
        file.put("status", result.status());
        file.set("body", readBody(result.body()));

        Path path = FOLDER.resolve(result.promptVersion()).resolve(result.caseId() + "-" + result.attempt() + ".json");
        try {
            Files.createDirectories(path.getParent());
            json.writeValue(path.toFile(), file);
        } catch (IOException e) {
            throw new IllegalStateException("Could not save recording " + path, e);
        }
    }

    public List<Recording> loadAll() {
        if (!Files.isDirectory(FOLDER)) {
            throw new IllegalStateException("No recordings in " + FOLDER + ". Run once with -Deval.mode=record first.");
        }
        List<Recording> recordings = new ArrayList<>();
        try (Stream<Path> files = Files.walk(FOLDER)) {
            for (Path path : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                JsonNode file = json.readTree(path.toFile());
                recordings.add(new Recording(
                        file.get("caseId").asText(),
                        file.get("promptVersion").asText(),
                        file.get("attempt").asInt(),
                        file.get("meetingDate").asText(),
                        file.get("status").asInt(),
                        json.writeValueAsString(file.get("body"))));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read recordings", e);
        }
        return recordings;
    }

    /** Keeps the body as JSON in the file (readable in a diff); falls back to plain text. */
    private JsonNode readBody(String body) {
        try {
            return json.readTree(body);
        } catch (IOException e) {
            return json.getNodeFactory().textNode(body);
        }
    }
}
