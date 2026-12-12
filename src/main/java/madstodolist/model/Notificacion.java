package madstodolist.model;

public class Notificacion {

    private Long id;
    private Usuario destinatario;
    private String mensaje;
    private boolean leida = false;

    public Notificacion() {}

    public Notificacion(Usuario destinatario, String mensaje) {
        this.destinatario = destinatario;
        this.mensaje = mensaje;
    }

    public Long getId() { return id; }
    public Usuario getDestinatario() { return destinatario; }
    public String getMensaje() { return mensaje; }
    public boolean isLeida() { return leida; }
}