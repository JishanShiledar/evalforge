package dev.evalforge.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** One action item as returned by the NoteMind API. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ActionItem(String task, String owner, String dueDate) {
}
