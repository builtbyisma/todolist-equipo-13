package madstodolist.model;

import java.time.LocalDateTime;

public class Cita {

    public static final String ESTADO_PENDIENTE = "Pendiente";
    public static final String ESTADO_ACEPTADA = "Aceptada";
    public static final String ESTADO_RECHAZADA = "Rechazada";
    public static final String ESTADO_CANCELADA = "Cancelada";

    private Long id;
    private Usuario remitente;
    private Usuario destinatario;
    private String motivo;
    private LocalDateTime fechaHora;
    private String estado;

    public Cita() {}

    public Cita(Usuario remitente, Usuario destinatario, String motivo, LocalDateTime fechaHora) {
        this.remitente = remitente;
        this.destinatario = destinatario;
        this.motivo = motivo;
        this.fechaHora = fechaHora;
        this.estado = ESTADO_PENDIENTE;
    }

    public Long getId() { return id; }
    public Usuario getRemitente() { return remitente; }
    public Usuario getDestinatario() { return destinatario; }
    public String getMotivo() { return motivo; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
}