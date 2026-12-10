package madstodolist.service.ai;

/**
 * Interfaz común (patrón Adapter) para desacoplar la lógica de negocio
 * del proveedor LLM concreto (Ollama local, OpenAI, Anthropic, Gemini, etc.).
 */
public interface LlmProvider {

    /**
     * Envía un par de prompts (sistema y usuario) esperando una salida estructurada en JSON.
     *
     * @param systemPrompt instrucciones de sistema y esquema JSON esperado
     * @param userPrompt   entrada del usuario o contexto de la tarea
     * @return cadena JSON devuelta por el modelo
     */
    String generarJson(String systemPrompt, String userPrompt);

    String getNombreProveedor();

    String getModelo();
}
