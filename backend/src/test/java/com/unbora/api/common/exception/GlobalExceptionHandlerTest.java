package com.unbora.api.common.exception;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    @RestController
    static class Sample {
        @GetMapping("/number")
        String number(@RequestParam int value) { return "ok" + value; }

        @PostMapping("/body")
        String body(@RequestBody Map<String, Object> body) { return "ok"; }

        @GetMapping("/broken")
        String broken() { throw new IllegalStateException("jdbc:postgresql://db-interno:5432"); }

        @GetMapping("/denied")
        String denied() { throw new AccessDeniedException("sem papel"); }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Sample())
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void clientMistakesAreNotServerErrors() throws Exception {
        mvc.perform(get("/number")).andExpect(status().isBadRequest());
        mvc.perform(get("/number").param("value", "abc")).andExpect(status().isBadRequest());
        mvc.perform(post("/number")).andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/body").contentType(APPLICATION_JSON).content("{quebrado")).andExpect(status().isBadRequest());
    }

    @Test
    void internalDetailStaysOutOfTheResponse() throws Exception {
        mvc.perform(get("/broken")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Erro interno do servidor ao processar a requisição"));
    }

    @Test
    void accessDeniedIsLeftToSpringSecurity() {
        assertThrows(Exception.class, () -> mvc.perform(get("/denied")));
    }
}
