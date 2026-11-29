package dev.evalforge.dataset;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.evalforge.model.EvalCase;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Loads src/test/resources/dataset/golden-dataset.json. */
public class GoldenDataset {

    private static final String PATH = "/dataset/golden-dataset.json";

    private final List<EvalCase> cases;

    public GoldenDataset() {
        try (InputStream in = getClass().getResourceAsStream(PATH)) {
            if (in == null) {
                throw new IllegalStateException(PATH + " not found");
            }
            cases = new ObjectMapper().readValue(in, new TypeReference<List<EvalCase>>() { });
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + PATH, e);
        }
        checkIdsAreUnique();
    }

    public List<EvalCase> cases() {
        return cases;
    }

    public Optional<EvalCase> find(String id) {
        return cases.stream().filter(c -> c.id().equals(id)).findFirst();
    }

    private void checkIdsAreUnique() {
        Set<String> seen = new HashSet<>();
        for (EvalCase c : cases) {
            if (!seen.add(c.id())) {
                throw new IllegalStateException("Duplicate case id in dataset: " + c.id());
            }
        }
    }
}
