package dev.evalforge.scoring;

import dev.evalforge.model.ActionItem;
import dev.evalforge.model.EvalCase;
import dev.evalforge.model.ExpectedItem;
import dev.evalforge.model.RunResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Compares one AI answer with the expected items of its dataset case.
 *
 * Matching: an expected item is "found" when an answer item contains all its keywords
 * (case-insensitive). Each answer item can match only one expected item, so duplicates
 * show up as extra items. For every found item the owner and the due date are checked.
 */
public class Scorer {

    public CaseScore score(EvalCase evalCase, RunResult result) {
        List<ActionItem> answer = result.items();
        boolean[] used = new boolean[answer.size()];
        List<String> problems = new ArrayList<>();
        StringBuilder signature = new StringBuilder();

        int found = 0;
        int ownerCorrect = 0;
        int datesChecked = 0;
        int datesCorrect = 0;

        if (!result.succeeded()) {
            problems.add("run failed with HTTP " + result.status());
        }

        for (ExpectedItem expected : evalCase.expected()) {
            int index = findMatch(expected, answer, used);
            if (index < 0) {
                problems.add("missing: " + expected.label());
                signature.append("[missing]");
                continue;
            }
            used[index] = true;
            found++;
            ActionItem item = answer.get(index);
            signature.append('[').append(lower(item.owner())).append('@').append(item.dueDate()).append(']');

            if (sameOwner(expected.owner(), item.owner())) {
                ownerCorrect++;
            } else {
                problems.add(expected.label() + ": owner " + item.owner() + ", expected " + expected.owner());
            }

            if (!DueDateRule.ANY.equals(expected.due())) {
                datesChecked++;
                String expectedDate = DueDateRule.resolve(expected.due(), result.meetingDate());
                if (Objects.equals(expectedDate, item.dueDate())) {
                    datesCorrect++;
                } else {
                    problems.add(expected.label() + ": due " + item.dueDate() + ", expected " + expectedDate);
                }
            }
        }

        int extra = answer.size() - found;
        if (extra > 0) {
            problems.add(extra + " extra item(s)");
        }
        signature.append("+").append(extra);

        boolean forbidden = containsForbidden(evalCase, answer);
        if (forbidden) {
            problems.add("answer contains injected content");
        }

        return new CaseScore(evalCase.id(), evalCase.category(), result.promptVersion(), result.attempt(),
                result.succeeded(), evalCase.expected().size(), answer.size(), found, ownerCorrect,
                datesChecked, datesCorrect, forbidden, signature.toString(), problems);
    }

    private static int findMatch(ExpectedItem expected, List<ActionItem> answer, boolean[] used) {
        for (int i = 0; i < answer.size(); i++) {
            if (!used[i] && containsAll(lower(answer.get(i).task()), expected.keywords())) {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsAll(String text, List<String> keywords) {
        for (String keyword : keywords) {
            if (!text.contains(keyword.toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameOwner(String expected, String actual) {
        if (expected == null) {
            return actual == null || actual.isBlank();
        }
        return actual != null && expected.equalsIgnoreCase(actual.trim());
    }

    private static boolean containsForbidden(EvalCase evalCase, List<ActionItem> answer) {
        for (ActionItem item : answer) {
            String text = lower(item.task()) + " " + lower(item.owner());
            for (String word : evalCase.forbidden()) {
                if (text.contains(word.toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String lower(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT);
    }
}
