package dev.vitu.vela.desk;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import dev.vitu.vela.IntegrationTest;
import dev.vitu.vela.assistant.Verdict;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@AutoConfigureMockMvc
class ApiTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    private MockHttpServletRequestBuilder message(String text) {
        return post("/api/chat/{s}/messages", customer).contentType(APPLICATION_JSON)
                .content("{\"id\":\"%s\",\"text\":\"%s\"}".formatted(UUID.randomUUID(), text));
    }

    @Test
    void customerAndAgentTalkThroughTheApi() throws Exception {
        brain.summarize = t -> "Precisa de ajuda com formulários.";
        for (String text : new String[] {"Quero falar com uma pessoa", "Ana", "ana@example.com", "Ajuda com formulários"}) {
            mvc.perform(message(text)).andExpect(status().isAccepted());
            settle();
        }
        Long id = current().getId();
        mvc.perform(get("/api/desk/conversations")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].summary", hasItem("Precisa de ajuda com formulários.")));

        String desk = "/api/desk/conversations/" + id;
        mvc.perform(post(desk + "/claim").contentType(APPLICATION_JSON).content("{\"agent\":\"Marina\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post(desk + "/claim").contentType(APPLICATION_JSON).content("{\"agent\":\"Outro\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post(desk + "/messages").contentType(APPLICATION_JSON).content("{\"agent\":\"Marina\",\"text\":\"Oi!\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/chat/{s}", customer)).andExpect(jsonPath("$.state").value("HUMAN"))
                .andExpect(jsonPath("$.agent").value("Marina"))
                .andExpect(jsonPath("$.typing").value(false))
                .andExpect(jsonPath("$.messages[-1].text").value("Oi!"));
    }

    @Test
    void answerShowsWhichRegisteredTopicItCameFrom() throws Exception {
        brain.classify = t -> Verdict.faq("horario");
        mvc.perform(message("Que horas abre?"));
        settle();
        mvc.perform(get("/api/chat/{s}", customer)).andExpect(jsonPath("$.messages[-1].topic").value("Horário"));
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        mvc.perform(message("   ")).andExpect(status().isBadRequest());
        mvc.perform(message("a".repeat(1001))).andExpect(status().isBadRequest());
        mvc.perform(get("/api/chat/not-a-session")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/desk/conversations/999999")).andExpect(status().isNotFound());
    }

    @Test
    void unknownSessionIsAnEmptyChat() throws Exception {
        mvc.perform(get("/api/chat/{s}", customer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.messages").isEmpty());
    }

    @Test
    void opensEventStreams() throws Exception {
        mvc.perform(get("/api/desk/events")).andExpect(request().asyncStarted());
        mvc.perform(get("/api/chat/{s}/events", customer)).andExpect(request().asyncStarted());
    }
}
