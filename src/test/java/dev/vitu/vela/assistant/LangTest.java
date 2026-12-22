package dev.vitu.vela.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LangTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Quanto custa?|PT", "oi|PT", "Me chamo Ana Souza|PT", "vcs abrem sábado|PT", "How much is it?|EN", "hello|EN", "Tell me the price|EN", "Do you open on Saturday|EN"})
    void detectsLanguage(String text, Lang expected) {
        assertThat(Lang.detect(text, expected == Lang.PT ? Lang.EN : Lang.PT)).isEqualTo(expected);
    }

    @Test
    void keepsLanguageWhenTextDoesNotTell() {
        assertThat(Lang.detect("Ana Souza", Lang.EN)).isEqualTo(Lang.EN);
        assertThat(Lang.detect("john@example.com", Lang.EN)).isEqualTo(Lang.EN);
        assertThat(Lang.detect("No", Lang.EN)).isEqualTo(Lang.EN);
        assertThat(Lang.detect("+55 11 90000-0000", Lang.PT)).isEqualTo(Lang.PT);
    }
}
