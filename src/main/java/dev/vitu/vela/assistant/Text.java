package dev.vitu.vela.assistant;

import java.text.Normalizer;
import java.util.Locale;

public final class Text {

    private Text() {
    }

    /** Lower case, no accents, straight apostrophes and single spaces. */
    public static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKD)
                .replaceAll("[\\p{M}\\p{Cf}]", "")
                .replace('\u2019', '\'')
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .strip();
    }
}
