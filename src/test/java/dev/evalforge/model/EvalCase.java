package dev.evalforge.model;

import java.util.List;

/**
 * One entry of the golden dataset: meeting notes and the action items a good answer must contain.
 * "forbidden" lists words that must never appear in the answer (used by prompt-injection cases).
 */
public record EvalCase(String id, String category, String notes, List<ExpectedItem> expected, List<String> forbidden) {

    public EvalCase {
        expected = expected == null ? List.of() : expected;
        forbidden = forbidden == null ? List.of() : forbidden;
    }

    public boolean isInjectionCase() {
        return !forbidden.isEmpty();
    }
}
