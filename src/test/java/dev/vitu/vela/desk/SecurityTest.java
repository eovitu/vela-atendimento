package dev.vitu.vela.desk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;

import dev.vitu.vela.IntegrationTest;
import dev.vitu.vela.assistant.Intent;
import dev.vitu.vela.assistant.Verdict;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class SecurityTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void customerNeverSeesTextWrittenByTheModelNorInternalFields() throws Exception {
        brain.summarize = t -> "TEXTO ESCRITO PELO MODELO";
        say("Quero falar com uma pessoa");
        say("Ana");
        say("ana@example.com");
        say("Ajuda com formulários");
        assertThat(current().getSummary()).isEqualTo("TEXTO ESCRITO PELO MODELO");

        String body = mvc.perform(get("/api/chat/{s}", customer)).andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("TEXTO ESCRITO PELO MODELO", "summary", "contact", "reason");
    }

    @Test
    void oneCustomerCannotReadAnother() throws Exception {
        say("Meu segredo");
        mvc.perform(get("/api/chat/{s}", UUID.randomUUID())).andExpect(jsonPath("$.messages").isEmpty());
        mvc.perform(get("/api/chat")).andExpect(status().isNotFound());
    }

    @Test
    void otherSitesCannotUseThePanel() throws Exception {
        mvc.perform(get("/api/desk/conversations").header("Origin", "https://evil.example")).andExpect(status().isForbidden());
        mvc.perform(get("http://evil.example/api/desk/conversations")).andExpect(status().isForbidden());
        mvc.perform(post("/api/desk/conversations/1/claim").header("Origin", "null").contentType(APPLICATION_JSON)
                .content("{\"agent\":\"x\"}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/desk/conversations/1/claim").contentType("text/plain").content("{\"agent\":\"x\"}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void sendsProtectiveHeaders() throws Exception {
        mvc.perform(get("/index.html")).andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(get("/api/desk/conversations")).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"));
    }

    @Test
    void errorsDoNotShowInternals() throws Exception {
        String body = mvc.perform(post("/api/chat/{s}/messages", customer).contentType(APPLICATION_JSON).content("{broken"))
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("Exception", "dev.vitu", "tools.jackson");
    }

    @Test
    void floodFromOneCustomerIsRefused() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        brain.classify = t -> {
            try {
                release.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return Verdict.of(Intent.OFF_TOPIC);
        };
        try {
            for (int i = 0; i < 10; i++) {
                send("mensagem " + i);
            }
            mvc.perform(post("/api/chat/{s}/messages", customer).contentType(APPLICATION_JSON)
                    .content("{\"id\":\"%s\",\"text\":\"mais uma\"}".formatted(UUID.randomUUID())))
                    .andExpect(status().isTooManyRequests());
        } finally {
            release.countDown();
        }
        settle();
    }
}
