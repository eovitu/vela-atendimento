package dev.vitu.vela.assistant;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Combines the fixed rules with the model and never trusts the model's answer without checking it. */
@Component
public class Assistant {

    private static final Logger log = LoggerFactory.getLogger(Assistant.class);
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:[.,]\\d+)*");

    private static final int MAX_QUESTIONS = 3;

    /** Ends a question, or joins two of them: "quanto custa e vocês garantem...". */
    private static final Pattern NEXT_QUESTION = Pattern.compile("(?<=[?!.\\n])\\s+(?=\\S)|,?\\s+(?:e|and)\\s+(?="
            + "(?:quanto|qual|quais|que|como|onde|quando|voc[eê]s?|vcs?|posso|tem|t[eê]m|aceitam?"
            + "|how|what|which|where|when|who|do|does|can|could|will|would|are|is)\\b)", Pattern.CASE_INSENSITIVE);

    private final Guard guard;
    private final Brain brain;
    private final FaqCatalog catalog;

    public Assistant(Guard guard, Brain brain, FaqCatalog catalog) {
        this.guard = guard;
        this.brain = brain;
        this.catalog = catalog;
    }

    public Verdict decide(String text) {
        Verdict whole = guard.check(text).map(Verdict::of).orElseGet(() -> askModel(text));
        if (whole.intent() == Intent.MANIPULATION || whole.intent() == Intent.FAILED) {
            return whole;
        }
        String[] questions = NEXT_QUESTION.split(text.strip());
        if (questions.length < 2) {
            return whole;
        }
        // The other question decides what happens next, but the ones on the list still get their answer.
        Set<String> answers = new LinkedHashSet<>(whole.answers());
        Stream.of(questions).limit(MAX_QUESTIONS)
                .filter(q -> guard.check(q).isEmpty())
                .map(this::askModel)
                .forEach(v -> answers.addAll(v.answers()));
        return new Verdict(whole.intent(), List.copyOf(answers));
    }

    private Verdict askModel(String text) {
        long start = System.nanoTime();
        try {
            Verdict verdict = brain.classify(text);
            log.info("Model classified in {} ms: {}", (System.nanoTime() - start) / 1_000_000, verdict);
            return valid(verdict) ? verdict : Verdict.of(Intent.FAILED);
        } catch (RuntimeException e) {
            log.warn("Model failed after {} ms: {}", (System.nanoTime() - start) / 1_000_000, e.toString());
            return Verdict.of(Intent.FAILED);
        }
    }

    private boolean valid(Verdict verdict) {
        if (verdict == null || verdict.intent() == null) {
            return false;
        }
        return (verdict.intent() == Intent.FAQ) != verdict.answers().isEmpty()
                && verdict.answers().stream().allMatch(id -> catalog.find(id).isPresent());
    }

    /** Null when there is no trustworthy summary. The agent then works from the original text. */
    public String summarize(String caseText, Lang lang) {
        try {
            String summary = brain.summarize(caseText, lang);
            if (summary == null || summary.isBlank() || summary.length() > 500 || inventsNumbers(summary, caseText)) {
                log.warn("Summary rejected");
                return null;
            }
            return summary.strip();
        } catch (RuntimeException e) {
            log.warn("Summary failed: {}", e.toString());
            return null;
        }
    }

    private static boolean inventsNumbers(String summary, String source) {
        return !numbers(source).containsAll(numbers(summary));
    }

    private static Set<String> numbers(String text) {
        return NUMBER.matcher(text).results().map(MatchResult::group).collect(Collectors.toSet());
    }
}
