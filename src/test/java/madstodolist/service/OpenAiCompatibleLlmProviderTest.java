package madstodolist.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import madstodolist.config.IaProperties;
import madstodolist.service.ai.OpenAiCompatibleLlmProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

public class OpenAiCompatibleLlmProviderTest {

    private RestTemplate restTemplate;
    private MockRestServiceServer mockServer;
    private IaProperties properties;
    private OpenAiCompatibleLlmProvider provider;

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate();
        mockServer = MockRestServiceServer.createServer(restTemplate);
        properties = new IaProperties();
        properties.setProvider("gemini");
        properties.getOpenai().setApiKey("test-gemini-key");
        provider = new OpenAiCompatibleLlmProvider(properties, restTemplate, new ObjectMapper());
    }

    @Test
    public void openAiCompatibleProviderEnviaPeticionAGeminiYExtraeJson() {
        String respuestaGemini = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"{\\\"descripcion\\\":\\\"Plan de estudio\\\"}\"}}]}";

        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-gemini-key"))
                .andExpect(jsonPath("$.model").value("gemini-flash-latest"))
                .andExpect(jsonPath("$.response_format.type").value("json_object"))
                .andRespond(withSuccess(respuestaGemini, MediaType.APPLICATION_JSON));

        String json = provider.generarJson("Sistema", "Usuario");

        mockServer.verify();
        assertThat(json).isEqualTo("{\"descripcion\":\"Plan de estudio\"}");
        assertThat(provider.getNombreProveedor()).isEqualTo("gemini");
        assertThat(provider.getModelo()).isEqualTo("gemini-flash-latest");
    }

    @Test
    public void openAiCompatibleProviderValidaApiKeyYErroresHttp() {
        properties.getOpenai().setApiKey("");
        assertThatThrownBy(() -> provider.generarJson("Sistema", "Usuario"))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("GEMINI_API_KEY");

        properties.getOpenai().setApiKey("clave-invalida");
        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withUnauthorizedRequest());

        assertThatThrownBy(() -> provider.generarJson("Sistema", "Usuario"))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("401");

        mockServer.verify();
    }
}
