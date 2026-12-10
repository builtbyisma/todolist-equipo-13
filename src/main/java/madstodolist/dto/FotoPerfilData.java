package madstodolist.dto;

// Data Transfer Object para la clase FotoPerfil
public class FotoPerfilData {

    private final byte[] contenido;
    private final String tipo; // "image/jpeg" o "image/png"

    public FotoPerfilData(byte[] contenido, String tipo) {
        this.contenido = contenido;
        this.tipo = tipo;
    }

    public byte[] getContenido() { return contenido; }
    public String getTipo() { return tipo; }
}
