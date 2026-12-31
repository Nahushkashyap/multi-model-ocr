package io.github.nahushkashyap.ocr.io;

// Levenshtein edit distance, and the character error rate built from it.
public class TextScoring {

    // Null when the job carries no expected text, which means "not scored".
    public static Double characterErrorRate(String expected, String actual) {
        if (expected == null || expected.isBlank()) {
            return null;
        }
        String reference = normalise(expected);
        return (double) normalisedEditDistance(expected, actual) / reference.length();
    }

    // Whitespace is normalised first, so a line break where a space was expected is
    // not counted as an error.
    public static int normalisedEditDistance(String expected, String actual) {
        String a = normalise(expected == null ? "" : expected);
        String b = normalise(actual == null ? "" : actual);

        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];

        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int substitution = previous[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), substitution);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }

    public static String normalise(String text) {
        return text.replaceAll("\\s+", " ").trim();
    }
}
