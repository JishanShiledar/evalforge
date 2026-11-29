package dev.evalforge.model;

import java.time.LocalDate;
import java.util.List;

/**
 * The answer to one call of POST /api/runs.
 *
 * @param attempt     1 for the main run; 2, 3, ... for the consistency repeats
 * @param meetingDate the day the notes were sent (relative dates such as "tomorrow" are counted from it)
 * @param body        the raw JSON response, kept for the schema check and for recordings
 */
public record RunResult(String caseId, String promptVersion, int attempt, int status, String body,
                        List<ActionItem> items, LocalDate meetingDate) {

    public boolean succeeded() {
        return status == 201;
    }
}
