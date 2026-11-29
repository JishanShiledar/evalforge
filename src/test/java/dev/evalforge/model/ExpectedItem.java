package dev.evalforge.model;

import java.util.List;

/**
 * An action item the AI is expected to find.
 *
 * @param keywords words that must all appear in the AI's task text (case does not matter)
 * @param owner    expected owner, or null when the notes name nobody
 * @param due      due date rule, see {@link dev.evalforge.scoring.DueDateRule}
 */
public record ExpectedItem(List<String> keywords, String owner, String due) {

    public String label() {
        return String.join(" + ", keywords);
    }
}
