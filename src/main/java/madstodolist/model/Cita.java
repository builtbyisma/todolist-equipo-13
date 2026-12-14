package madstodolist.model;

import javax.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import javax.validation.constraints.NotNull;

@Entity
@Table(name = "citas")
public class Cita implements Serializable {

    public static final String ESTADO_PENDIENTE = "PENDIENTE";
    public static final String ESTADO_RECHAZADA = "RECHAZADA";
    public static final String ESTADO_CANCELADA = "CANCELADA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "remitente_id")
    private Usuario remitente;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "destinatario_id")
    private Usuario destinatario;

    @NotNull
    private String motivo;

    @NotNull
    private LocalDateTime fechaHora;

    @NotNull
    private String estado = ESTADO_PENDIENTE;

    public static final String ESTADO_ACEPTADA = "ACEPTADA";

    public Cita() {}

    public Cita(Usuario remitente, Usuario destinatario, String motivo, LocalDateTime fechaHora) {
        this.remitente = remitente;
        this.destinatario = destinatario;
        this.motivo = motivo;
        this.fechaHora = fechaHora;
    }

    public Long getId() { return id; }
    public Usuario getRemitente() { return remitente; }
    public Usuario getDestinatario() { return destinatario; }
    public String getMotivo() { return motivo; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Cita)) return false;
        Cita cita = (Cita) o;
        if (id != null && cita.id != null) return Objects.equals(id, cita.id);
        return Objects.equals(remitente, cita.remitente)
                && Objects.equals(destinatario, cita.destinatario)
                && Objects.equals(fechaHora, cita.fechaHora);
    }

    @Override
    public int hashCode() {
        return Objects.hash(remitente, destinatario, fechaHora);
    }

    @OneToOne
    @JoinColumn(name = "tarea_id")
    private Tarea tarea;

    public Tarea getTarea() { return tarea; }
    public void setTarea(Tarea tarea) { this.tarea = tarea; }

        // Tarea del remitente vinculada a la cita (la de "tarea" es la del destinatario)
    @OneToOne
    @JoinColumn(name = "tarea_remitente_id")
    private Tarea tareaRemitente;

    public Tarea getTareaRemitente() { return tareaRemitente; }
    public void setTareaRemitente(Tarea tareaRemitente) { this.tareaRemitente = tareaRemitente; }
}