package madstodolist.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import madstodolist.config.IaProperties;
import madstodolist.service.ai.OllamaLlmProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

public class OllamaLlmProviderTest {

    private RestTemplate restTemplate;
    private MockRestServiceServer mockServer;
    private OllamaLlmProvider provider;

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate();
        mockServer = MockRestServiceServer.createServer(restTemplate);
        IaProperties properties = new IaProperties();
        provider = new OllamaLlmProvider(properties, restTemplate, new ObjectMapper());
    }

    @Test
    public void ollamaLlmProviderEnviaPeticionConModeloGranite4SinRazonamientoYFormatoJson() {
        String respuestaOllama = "{\"message\":{\"role\":\"assistant\",\"content\":\"{\\\"descripcion\\\":\\\"Preparar diapositivas\\\"}\"}}";

        mockServer.expect(requestTo("http://localhost:11434/api/chat"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.model").value("granite4:3b"))
                .andExpect(jsonPath("$.stream").value(false))
                .andExpect(jsonPath("$.think").value(false))
                .andExpect(jsonPath("$.format").value("json"))
                .andExpect(jsonPath("$.options.temperature").value(0.2))
                .andExpect(jsonPath("$.options.num_predict").value(512))
                .andExpect(jsonPath("$.messages[0].role").value("system"))
                .andExpect(jsonPath("$.messages[0].content").value("Sistema"))
                .andExpect(jsonPath("$.messages[1].role").value("user"))
                .andExpect(jsonPath("$.messages[1].content").value("Usuario"))
                .andRespond(withSuccess(respuestaOllama, MediaType.APPLICATION_JSON));

        String json = provider.generarJson("Sistema", "Usuario");

        mockServer.verify();
        assertThat(json).isEqualTo("{\"descripcion\":\"Preparar diapositivas\"}");
        assertThat(provider.getNombreProveedor()).isEqualTo("ollama");
        assertThat(provider.getModelo()).isEqualTo("granite4:3b");
    }

    @Test
    public void ollamaLlmProviderLanzaIaServiceExceptionCuandoServicioNoEstaDisponible() {
        mockServer.expect(requestTo("http://localhost:11434/api/chat"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(request -> {
                    throw new ConnectException("Connection refused");
                });

        assertThatThrownBy(() -> provider.generarJson("Sistema", "Usuario"))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("Ollama");

        mockServer.verify();
    }

    @Test
    public void ollamaLlmProviderLanzaIaServiceExceptionEnTimeoutDeCpu() {
        mockServer.expect(requestTo("http://localhost:11434/api/chat"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(request -> {
                    throw new SocketTimeoutException("Read timed out");
                });

        assertThatThrownBy(() -> provider.generarJson("Sistema", "Usuario"))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("timeout");

        mockServer.verify();
    }

    @Test
    public void ollamaLlmProviderLanzaIaServiceExceptionCuandoRespuestaHttpOJsonEsInvalido() {
        mockServer.expect(requestTo("http://localhost:11434/api/chat"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withServerError());

        assertThatThrownBy(() -> provider.generarJson("Sistema", "Usuario"))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("500");

        mockServer.verify();
        mockServer.reset();

        mockServer.expect(requestTo("http://localhost:11434/api/chat"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"done\":true}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> provider.generarJson("Sistema", "Usuario"))
                .isInstanceOf(IaServiceException.class)
                .hasMessageContaining("contenido");

        mockServer.verify();
    }
}
