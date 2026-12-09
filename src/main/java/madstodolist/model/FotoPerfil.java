package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;

// La foto se guarda en su propia tabla para no cargar la imagen
// cada vez que se consulta un usuario
@Entity
@Table(name = "fotos_perfil")
public class FotoPerfil implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int MAX_BYTES = 2 * 1024 * 1024; // 2 MB

    // Comparte el identificador del usuario: como máximo una foto por usuario
    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @NotNull
    @Column(length = MAX_BYTES)
    private byte[] contenido;

    @NotNull
    private String tipo; // Tipo de imagen: "image/jpeg" o "image/png"

    // Constructor vacío necesario para JPA/Hibernate.
    // No debe usarse desde la aplicación.
    public FotoPerfil() {}

    public FotoPerfil(Usuario usuario) {
        this.usuario = usuario;
    }

    public byte[] getContenido() { return contenido; }
    public void setContenido(byte[] contenido) { this.contenido = contenido; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
}
