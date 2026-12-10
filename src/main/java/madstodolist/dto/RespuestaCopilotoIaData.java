package madstodolist.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class RespuestaCopilotoIaData implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean aceptada;
    private String mensaje;
    private List<TareaCreadaIaData> tareasCreadas = new ArrayList<>();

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
}
