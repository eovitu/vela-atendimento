package dev.vitu.vela.assistant;

import java.util.Arrays;
import java.util.Set;

public enum Lang {
    PT, EN;

    private static final Set<String> PT_WORDS = Set.of("a", "o", "os", "as", "um", "uma", "e", "de", "do", "da", "em",
            "na", "que", "qual", "quais", "quanto", "quando", "onde", "como", "para", "pra", "por", "com", "sem",
            "eu", "voce", "voces", "vcs", "vc", "meu", "minha", "meus", "minhas", "sou", "nao", "sim", "oi", "ola",
            "bom", "boa", "dia", "tarde", "noite", "obrigado", "obrigada", "quero", "preciso", "posso", "tenho",
            "me", "chamo", "visto", "atendimento", "horario", "falar", "pessoa", "custa", "preco", "documentos", "ajuda", "ate");
    private static final Set<String> EN_WORDS = Set.of("the", "an", "is", "are", "am", "of", "in", "on", "at", "to",
            "for", "with", "what", "which", "how", "much", "many", "when", "where", "who", "why", "i", "you", "your",
            "my", "we", "do", "does", "can", "could", "will", "would", "it", "and", "or", "not", "yes", "hi",
            "hello", "hey", "good", "morning", "afternoon", "thanks", "thank", "please", "want", "need", "have",
            "visa", "price", "cost", "open", "hours", "talk", "speak", "person", "documents", "help", "name");

    /** Language of the text, or the fallback when the words do not settle it (a name, a number, an e-mail, which would
     * otherwise read as Portuguese because of ".com"). */
    public static Lang detect(String text, Lang fallback) {
        String[] words = Text.normalize(text).replaceAll("\\S*[@/]\\S*", " ").split("[^a-z]+");
        long pt = Arrays.stream(words).filter(PT_WORDS::contains).count();
        long en = Arrays.stream(words).filter(EN_WORDS::contains).count();
        return pt == en ? fallback : pt > en ? PT : EN;
    }
}
