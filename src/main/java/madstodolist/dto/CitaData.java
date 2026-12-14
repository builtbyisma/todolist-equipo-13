package madstodolist.dto;

import java.time.LocalDateTime;

public class CitaData {

    private Long id;
    private Long remitenteId;
    private Long destinatarioId;
    private String motivo;
    private LocalDateTime fechaHora;
    private String estado;
    private Long tareaId;
    private Long tareaRemitenteId;
    private String remitenteEmail;
    private String destinatarioEmail;


    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRemitenteId() { return remitenteId; }
    public void setRemitenteId(Long remitenteId) { this.remitenteId = remitenteId; }

    public Long getDestinatarioId() { return destinatarioId; }
    public void setDestinatarioId(Long destinatarioId) { this.destinatarioId = destinatarioId; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

    public LocalDateTime getFechaHora() { return fechaHora; }
    public void setFechaHora(LocalDateTime fechaHora) { this.fechaHora = fechaHora; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public Long getTareaId() { return tareaId; }
    public void setTareaId(Long tareaId) { this.tareaId = tareaId; }

    public Long getTareaRemitenteId() { return tareaRemitenteId; }
    public void setTareaRemitenteId(Long tareaRemitenteId) { this.tareaRemitenteId = tareaRemitenteId; }

    public String getRemitenteEmail() { return remitenteEmail; }
    public void setRemitenteEmail(String remitenteEmail) { this.remitenteEmail = remitenteEmail; }

    public String getDestinatarioEmail() { return destinatarioEmail; }
    public void setDestinatarioEmail(String destinatarioEmail) { this.destinatarioEmail = destinatarioEmail; }
}