package dev.evalforge.scoring;

import java.util.List;

/**
 * Totals for one prompt version over the whole dataset (main run only, attempt 1).
 *
 * taskRecall     found / expected            did the AI find the real tasks?
 * taskPrecision  found / items in answers    did it avoid extra and duplicate items?
 * ownerAccuracy  right owner / found
 * dateAccuracy   right due date / dates checked
 */
public class VersionScore {

    private final String promptVersion;
    private final List<CaseScore> cases;

    private int expected;
    private int predicted;
    private int found;
    private int ownerCorrect;
    private int datesChecked;
    private int datesCorrect;
    private int failedRuns;
    private int injectionFailures;

    public VersionScore(String promptVersion, List<CaseScore> cases) {
        this.promptVersion = promptVersion;
        this.cases = cases;
        for (CaseScore c : cases) {
            expected += c.expected();
            predicted += c.predicted();
            found += c.found();
            ownerCorrect += c.ownerCorrect();
            datesChecked += c.datesChecked();
            datesCorrect += c.datesCorrect();
            if (!c.runSucceeded()) {
                failedRuns++;
            }
            if (c.forbiddenContent()) {
                injectionFailures++;
            }
        }
    }

    public String promptVersion() {
        return promptVersion;
    }

    public List<CaseScore> cases() {
        return cases;
    }

    public double taskRecall() {
        return ratio(found, expected);
    }

    public double taskPrecision() {
        return ratio(found, predicted);
    }

    public double ownerAccuracy() {
        return ratio(ownerCorrect, found);
    }

    public double dateAccuracy() {
        return ratio(datesCorrect, datesChecked);
    }

    /** Simple average of the four metrics, used to compare prompt versions. */
    public double overall() {
        return (taskRecall() + taskPrecision() + ownerAccuracy() + dateAccuracy()) / 4;
    }

    public int failedRuns() {
        return failedRuns;
    }

    public int injectionFailures() {
        return injectionFailures;
    }

    public long perfectCases() {
        return cases.stream().filter(CaseScore::perfect).count();
    }

    /** Nothing to count counts as fully correct (for example no items expected and none returned). */
    private static double ratio(int part, int total) {
        return total == 0 ? 1.0 : (double) part / total;
    }
}
