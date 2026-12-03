package dev.portfolio.tasks.task;

/** Normalises user-entered text: trims it and drops control characters (tabs are kept). */
final class PlainText {

    private PlainText() {
    }

    static String clean(String value) {
        return value == null ? null : value.replaceAll("[\\p{Cntrl}&&[^\\t]]", "").strip();
    }
}
