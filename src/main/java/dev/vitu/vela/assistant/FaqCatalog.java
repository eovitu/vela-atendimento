package dev.vitu.vela.assistant;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The registered questions and answers, the only content the assistant can send. */
@Component
public class FaqCatalog {

    private final Map<String, Faq> byId = new LinkedHashMap<>();

    public FaqCatalog(JsonMapper json, @Value("${vela.faq:classpath:faq.json}") Resource file) throws IOException {
        try (InputStream in = file.getInputStream()) {
            for (Faq faq : json.readValue(in, new TypeReference<List<Faq>>() { })) {
                if (byId.put(faq.id(), faq) != null) {
                    throw new IllegalStateException("Duplicate FAQ id: " + faq.id());
                }
            }
        }
    }

    public List<Faq> all() {
        return List.copyOf(byId.values());
    }

    public Optional<Faq> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }
}
