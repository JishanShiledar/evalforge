package dev.evalforge.scoring;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.TemporalAdjusters;

/**
 * Turns the "due" rule of an expected item into a date, counted from the meeting date.
 * Rules are used instead of fixed dates because "tomorrow" means a different day on every run.
 *
 * <pre>
 *   none          no due date expected (the answer must be null)
 *   any           not checked (the notes are too vague, e.g. "this week")
 *   plus:N        N days after the meeting (plus:0 = today, plus:1 = tomorrow)
 *   next:FRIDAY   the next Friday after the meeting day
 *   nextweek      the Monday of next week
 *   on:12-04      4 December; next year if that day has already passed
 * </pre>
 */
public final class DueDateRule {

    public static final String ANY = "any";

    private DueDateRule() {
    }

    /** The expected date as YYYY-MM-DD, or null for "none". Not for "any". */
    public static String resolve(String rule, LocalDate meetingDate) {
        if (rule.equals("none")) {
            return null;
        }
        if (rule.equals("nextweek")) {
            return meetingDate.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).toString();
        }
        if (rule.startsWith("plus:")) {
            int days = Integer.parseInt(rule.substring("plus:".length()));
            return meetingDate.plusDays(days).toString();
        }
        if (rule.startsWith("next:")) {
            DayOfWeek day = DayOfWeek.valueOf(rule.substring("next:".length()));
            return meetingDate.with(TemporalAdjusters.next(day)).toString();
        }
        if (rule.startsWith("on:")) {
            LocalDate date = MonthDay.parse("--" + rule.substring("on:".length())).atYear(meetingDate.getYear());
            if (date.isBefore(meetingDate)) {
                date = date.plusYears(1);
            }
            return date.toString();
        }
        throw new IllegalArgumentException("Unknown due date rule: " + rule);
    }
}
