package madstodolist.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RespuestaCopilotoIaData implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean aceptada;
    private String accion;
    private String mensaje;
    private boolean requiereConfirmacion;
    private List<TareaCreadaIaData> tareasCreadas = new ArrayList<>();
    private List<TareaData> tareasRecomendadas = new ArrayList<>();
    private List<TareaData> tareasActualizadas = new ArrayList<>();
    private List<TareaData> tareasEliminadas = new ArrayList<>();
    private List<TareaData> tareasPendientesEliminar = new ArrayList<>();
    private Map<Long, String> nombresEquipoPorId = new LinkedHashMap<>();

    public RespuestaCopilotoIaData() {
    }

    public RespuestaCopilotoIaData(boolean aceptada, String mensaje, List<TareaCreadaIaData> tareasCreadas) {
        this.aceptada = aceptada;
        this.mensaje = mensaje;
        this.tareasCreadas = tareasCreadas != null ? tareasCreadas : new ArrayList<>();
    }

    public boolean isAceptada() {
        return aceptada;
    }

    public void setAceptada(boolean aceptada) {
        this.aceptada = aceptada;
    }

    public String getAccion() {
        return accion;
    }

    public void setAccion(String accion) {
        this.accion = accion;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }

    public List<TareaCreadaIaData> getTareasCreadas() {
        return tareasCreadas;
    }

    public void setTareasCreadas(List<TareaCreadaIaData> tareasCreadas) {
        this.tareasCreadas = tareasCreadas != null ? tareasCreadas : new ArrayList<>();
    }

    public List<TareaData> getTareasRecomendadas() {
        return tareasRecomendadas;
    }

    public void setTareasRecomendadas(List<TareaData> tareasRecomendadas) {
        this.tareasRecomendadas = tareasRecomendadas != null ? tareasRecomendadas : new ArrayList<>();
    }

    public List<TareaData> getTareasActualizadas() {
        return tareasActualizadas;
    }

    public void setTareasActualizadas(List<TareaData> tareasActualizadas) {
        this.tareasActualizadas = tareasActualizadas != null ? tareasActualizadas : new ArrayList<>();
    }

    public List<TareaData> getTareasEliminadas() {
        return tareasEliminadas;
    }

    public void setTareasEliminadas(List<TareaData> tareasEliminadas) {
        this.tareasEliminadas = tareasEliminadas != null ? tareasEliminadas : new ArrayList<>();
    }

    public boolean isRequiereConfirmacion() {
        return requiereConfirmacion;
    }

    public void setRequiereConfirmacion(boolean requiereConfirmacion) {
        this.requiereConfirmacion = requiereConfirmacion;
    }

    public List<TareaData> getTareasPendientesEliminar() {
        return tareasPendientesEliminar;
    }

    public void setTareasPendientesEliminar(List<TareaData> tareasPendientesEliminar) {
        this.tareasPendientesEliminar = tareasPendientesEliminar != null ? tareasPendientesEliminar : new ArrayList<>();
    }

    public Map<Long, String> getNombresEquipoPorId() {
        return nombresEquipoPorId;
    }

    public void setNombresEquipoPorId(Map<Long, String> nombresEquipoPorId) {
        this.nombresEquipoPorId = nombresEquipoPorId != null ? nombresEquipoPorId : new LinkedHashMap<>();
    }
}
