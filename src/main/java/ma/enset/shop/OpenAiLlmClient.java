package ma.enset.shop;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Client pour un serveur compatible avec l'API OpenAI (Ollama, llama.cpp...). */
@Component
public class OpenAiLlmClient implements LlmClient {

    /** Un petit modele peut partir dans une reponse sans fin et bloquer le serveur. */
    private static final int MAX_ANSWER_TOKENS = 400;

    private final RestClient http;
    private final String model;
    private final ObjectMapper json;

    OpenAiLlmClient(@Value("${app.llm.base-url}") String baseUrl,
                    @Value("${app.llm.model}") String model,
                    ObjectMapper json) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofMinutes(3));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.model = model;
        this.json = json;
    }

    @Override
    public Reply complete(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        String body = json.writeValueAsString(
                Map.of("model", model, "temperature", 0.2, "max_tokens", MAX_ANSWER_TOKENS, "messages", messages,
                        "tools", tools));
        try {
            String response = http.post().uri("/v1/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON).body(body)
                    .retrieve().body(String.class);
            JsonNode message = json.readTree(response).path("choices").path(0).path("message");
            List<ToolCall> calls = new ArrayList<>();
            for (JsonNode call : message.path("tool_calls")) {
                JsonNode function = call.path("function");
                calls.add(new ToolCall(call.path("id").asString(""), function.path("name").asString(""),
                        parseArguments(function.path("arguments").asString("{}"))));
            }
            return new Reply(message.path("content").asString(""), calls);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Modele indisponible", e);
        }
    }

    private Map<String, Object> parseArguments(String arguments) {
        try {
            return json.readValue(arguments, new TypeReference<>() {});
        } catch (RuntimeException e) {
            return Map.of(); // un petit modele produit parfois un JSON invalide
        }
    }
}
