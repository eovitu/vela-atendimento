package dev.vitu.vela;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import dev.vitu.vela.assistant.Brain;
import dev.vitu.vela.assistant.Intent;
import dev.vitu.vela.assistant.Lang;
import dev.vitu.vela.assistant.Verdict;

/** Simulated model. Each test says what the model would answer. */
public class FakeBrain implements Brain {

    public final List<String> asked = new CopyOnWriteArrayList<>();
    public volatile Function<String, Verdict> classify;
    public volatile Function<String, String> summarize;

    public FakeBrain() {
        reset();
    }

    public void reset() {
        asked.clear();
        classify = text -> Verdict.of(Intent.UNKNOWN);
        summarize = text -> "Resumo simulado.";
    }

    @Override
    public Verdict classify(String customerText) {
        asked.add(customerText);
        return classify.apply(customerText);
    }

    @Override
    public String summarize(String caseText, Lang lang) {
        return summarize.apply(caseText);
    }
}
