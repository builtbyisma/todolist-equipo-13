package madstodolist.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import madstodolist.config.IaProperties;
import madstodolist.service.IaServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Adaptador para proveedores LLM compatibles con la API Chat Completions de OpenAI
 * (Google Gemini API, Groq, OpenAI, OpenRouter, etc.).
 */
@Component
@ConditionalOnExpression("'${todolist.ia.provider:ollama}'.equalsIgnoreCase('gemini') || '${todolist.ia.provider:ollama}'.equalsIgnoreCase('openai')")
public class OpenAiCompatibleLlmProvider implements LlmProvider {

    private static final Logger logger = LoggerFactory.getLogger(OpenAiCompatibleLlmProvider.class);

    private final IaProperties iaProperties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Autowired
    public OpenAiCompatibleLlmProvider(IaProperties iaProperties, ObjectMapper objectMapper) {
        this(iaProperties, crearRestTemplate(iaProperties), objectMapper);
    }

    public OpenAiCompatibleLlmProvider(IaProperties iaProperties, RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.iaProperties = iaProperties;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    private static RestTemplate crearRestTemplate(IaProperties iaProperties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(iaProperties.getOpenai().getConnectTimeoutMs());
        factory.setReadTimeout(iaProperties.getOpenai().getReadTimeoutMs());
        return new RestTemplate(factory);
    }

    @Override
    public String generarJson(String systemPrompt, String userPrompt) {
        String apiKey = iaProperties.getOpenai().getApiKey();
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IaServiceException("No se ha configurado la clave de API del asistente de IA (variable GEMINI_API_KEY).");
        }

        String url = normalizarBaseUrl(iaProperties.getOpenai().getBaseUrl()) + "/chat/completions";

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", iaProperties.getOpenai().getModel());
        body.put("temperature", iaProperties.getOpenai().getTemperature());
        body.put("response_format", Collections.singletonMap("type", "json_object"));
        body.put("messages", Arrays.asList(
                crearMensaje("system", systemPrompt),
                crearMensaje("user", userPrompt)
        ));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey.trim());
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        ResponseEntity<String> response;
        try {
            response = restTemplate.postForEntity(url, request, String.class);
        } catch (ResourceAccessException e) {
            if (esTimeout(e)) {
                throw new IaServiceException("El servicio de IA tardó demasiado en responder (timeout). Inténtalo de nuevo en unos momentos.", e);
            }
            throw new IaServiceException("No se pudo conectar con el servicio de IA. Comprueba tu conexión.", e);
        } catch (RestClientResponseException e) {
            logger.warn("Error HTTP {} del proveedor IA ({}): {}", e.getRawStatusCode(), url, e.getResponseBodyAsString());
            throw new IaServiceException("El proveedor de IA devolvió un error HTTP " + e.getRawStatusCode() + ".", e);
        }

        String responseBody = response.getBody();
        if (responseBody == null || responseBody.trim().isEmpty()) {
            throw new IaServiceException("El proveedor de IA devolvió una respuesta vacía.");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.size() == 0) {
                throw new IaServiceException("La respuesta del proveedor de IA no contiene opciones utilizables.");
            }
            String content = choices.get(0).path("message").path("content").asText("").trim();
            if (content.isEmpty()) {
                throw new IaServiceException("La respuesta del proveedor de IA no contiene contenido utilizable.");
            }
            return limpiarBloqueMarkdownJson(content);
        } catch (IaServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new IaServiceException("Respuesta inválida del proveedor de IA.", e);
        }
    }

    @Override
    public String getNombreProveedor() {
        return iaProperties.getProvider();
    }

    @Override
    public String getModelo() {
        return iaProperties.getOpenai().getModel();
    }

    private String limpiarBloqueMarkdownJson(String content) {
        String limpio = content.trim();
        if (limpio.startsWith("```")) {
            int primerSalto = limpio.indexOf('\n');
            if (primerSalto != -1) {
                limpio = limpio.substring(primerSalto + 1);
            }
            if (limpio.endsWith("```")) {
                limpio = limpio.substring(0, limpio.length() - 3);
            }
        }
        return limpio.trim();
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
            return "https://generativelanguage.googleapis.com/v1beta/openai";
        }
        String trimmed = baseUrl.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
