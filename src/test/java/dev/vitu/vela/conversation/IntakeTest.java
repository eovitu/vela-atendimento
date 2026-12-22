package dev.vitu.vela.conversation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class IntakeTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Ana Souza|Ana Souza", "Me chamo João da Silva.|João da Silva", "Oi, eu sou a Bia|Bia",
            "My name is Mary-Ann O'Neil|Mary-Ann O'Neil", "i'm Tom, nice to meet you|Tom", "Meu nome é Zé|Zé"})
    void readsName(String text, String name) {
        assertThat(Intake.name(text)).contains(name);
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "???", "!!!", ",", "eu queria saber uma coisa antes de dizer o meu nome"})
    void rejectsWhatIsNotAName(String text) {
        assertThat(Intake.name(text)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Aceita Pix", "vcs abrem sábado", "how much is it", "Can I pay by card"})
    void noticesQuestionsWithoutQuestionMark(String text) {
        assertThat(Intake.asksSomething(text)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Will Smith", "Ana Souza", "Can Yaman", "Temístocles"})
    void doesNotTakeNamesForQuestions(String text) {
        assertThat(Intake.asksSomething(text)).isFalse();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "meu email é ana@example.com, ok?|ana@example.com", "(11) 90000-0000|(11) 90000-0000",
            "call +1 555 010 0000 please|+1 555 010 0000"})
    void readsContact(String text, String contact) {
        assertThat(Intake.contact(text)).contains(contact);
    }

    @Test
    void rejectsShortNumbersAsContact() {
        assertThat(Intake.contact("12345")).isEmpty();
        assertThat(Intake.contact("não tenho")).isEmpty();
    }
}
