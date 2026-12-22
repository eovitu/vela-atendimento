package dev.vitu.vela.conversation;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.vitu.vela.assistant.Text;

/** Reads the name and the contact from what the customer typed. */
final class Intake {

    private static final Pattern NAME_PREFIX = Pattern.compile(
            "^((oi|olá|ola|hi|hello)[,!. ]+)?(o )?(meu nome é|meu nome e|me chamo|eu sou|sou|aqui é|aqui e"
                    + "|my name is|my name's|i am|i'm|this is|it's)\\s+((o|a)\\s+)?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern NAME = Pattern.compile("\\p{L}[\\p{L}\\p{M}'.-]*( \\p{L}[\\p{L}\\p{M}'.-]*){0,5}");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern PHONE = Pattern.compile("\\+?\\(?\\d[\\d ().-]{6,20}\\d");
    private static final Pattern REFUSAL = Pattern.compile(
            "\\b(prefiro nao|nao quero|nao vou|pular|skip|rather not|prefer not|don't want|do not want|no thanks)\\b|^(nao|no)$");
    private static final Pattern QUESTION = Pattern.compile(
            "\\?|^(qual|quais|quanto|quando|onde|como|por que|voces|vcs|tem|aceita\\w*|faz\\w*|atende\\w*|abre\\w*|posso|da pra"
                    + "|what|which|how|when|where|why|do you|does|is|are|(can|could) (you|i|we))\\b");

    private Intake() {
    }

    static Optional<String> name(String text) {
        String name = NAME_PREFIX.matcher(text.strip().replace('\u2019', '\'')).replaceFirst("")
                .split("[,;!\\n]", 2)[0].replaceAll("\\s+", " ").replaceAll("[. ]+$", "");
        return NAME.matcher(name).matches() && name.length() <= 80 ? Optional.of(name) : Optional.empty();
    }

    static Optional<String> contact(String text) {
        Matcher email = EMAIL.matcher(text);
        if (email.find()) {
            return Optional.of(email.group()).filter(e -> e.length() <= 120);
        }
        Matcher phone = PHONE.matcher(text);
        while (phone.find()) {
            long digits = phone.group().chars().filter(Character::isDigit).count();
            if (digits >= 8 && digits <= 15) {
                return Optional.of(phone.group().strip());
            }
        }
        return Optional.empty();
    }

    static boolean refuses(String text) {
        return REFUSAL.matcher(Text.normalize(text)).find();
    }

    static boolean asksSomething(String text) {
        return QUESTION.matcher(Text.normalize(text)).find();
    }
}
