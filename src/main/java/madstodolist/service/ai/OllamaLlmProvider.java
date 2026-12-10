package madstodolist.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import madstodolist.config.IaProperties;
import madstodolist.service.IaServiceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "todolist.ia.provider", havingValue = "ollama", matchIfMissing = true)
public class OllamaLlmProvider implements LlmProvider {

    private final IaProperties iaProperties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public OllamaLlmProvider(IaProperties iaProperties, ObjectMapper objectMapper) {
        this(iaProperties, crearRestTemplate(iaProperties), objectMapper);
    }

    public OllamaLlmProvider(IaProperties iaProperties, RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.iaProperties = iaProperties;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    private static RestTemplate crearRestTemplate(IaProperties iaProperties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(iaProperties.getOllama().getConnectTimeoutMs());
        factory.setReadTimeout(iaProperties.getOllama().getReadTimeoutMs());
        return new RestTemplate(factory);
    }

    @Override
    public String generarJson(String systemPrompt, String userPrompt) {
        String url = normalizarBaseUrl(iaProperties.getOllama().getBaseUrl()) + "/api/chat";

        Map<String, Object> options = new LinkedHashMap<>();
        options.put("temperature", iaProperties.getOllama().getTemperature());
        options.put("num_predict", iaProperties.getOllama().getNumPredict());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", iaProperties.getOllama().getModel());
        body.put("stream", false);
        body.put("think", iaProperties.getOllama().isThink());
        body.put("format", "json");
        body.put("options", options);
        body.put("messages", Arrays.asList(
                crearMensaje("system", systemPrompt),
                crearMensaje("user", userPrompt)
        ));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        ResponseEntity<String> response;
        try {
            response = restTemplate.postForEntity(url, request, String.class);
        } catch (ResourceAccessException e) {
            if (esTimeout(e)) {
                throw new IaServiceException("El servicio de IA tardó demasiado en responder (timeout). Inténtalo de nuevo en unos momentos.", e);
            }
            throw new IaServiceException("No se pudo conectar con el servicio local de Ollama. Comprueba que está en ejecución.", e);
        } catch (RestClientResponseException e) {
            throw new IaServiceException("El proveedor Ollama devolvió un error HTTP " + e.getRawStatusCode() + ".", e);
        }
        String responseBody = response.getBody();
        if (responseBody == null || responseBody.trim().isEmpty()) {
            throw new IaServiceException("El proveedor Ollama devolvió una respuesta vacía.");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode contentNode = root.path("message").path("content");
            if (contentNode.isMissingNode() || contentNode.isNull() || contentNode.asText().trim().isEmpty()) {
                throw new IaServiceException("La respuesta del proveedor Ollama no contiene contenido utilizable.");
            }
            return contentNode.asText();
        } catch (IaServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new IaServiceException("Respuesta inválida del proveedor Ollama", e);
        }
    }

    @Override
    public String getNombreProveedor() {
        return "ollama";
    }

    @Override
    public String getModelo() {
        return iaProperties.getOllama().getModel();
    }

    private boolean esTimeout(Throwable throwable) {
        Throwable actual = throwable;
        while (actual != null) {
            if (actual instanceof SocketTimeoutException) {
                return true;
            }
            actual = actual.getCause();
        }
        return false;
    }

    private Map<String, String> crearMensaje(String role, String content) {
        Map<String, String> msg = new LinkedHashMap<>();
        msg.put("role", role);
        msg.put("content", content == null ? "" : content);
        return msg;
    }

    private String normalizarBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            return "http://localhost:11434";
        }
        String trimmed = baseUrl.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
