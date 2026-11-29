package dev.evalforge.scoring;

import java.util.List;

/**
 * How well one answer matched one dataset case.
 *
 * @param signature short text describing what was found (used to compare repeated answers for consistency)
 * @param problems  readable list of everything that was wrong, for the report
 */
public record CaseScore(
        String caseId,
        String category,
        String promptVersion,
        int attempt,
        boolean runSucceeded,
        int expected,
        int predicted,
        int found,
        int ownerCorrect,
        int datesChecked,
        int datesCorrect,
        boolean forbiddenContent,
        String signature,
        List<String> problems) {

    public int extra() {
        return predicted - found;
    }

    public boolean perfect() {
        return problems.isEmpty();
    }
}
