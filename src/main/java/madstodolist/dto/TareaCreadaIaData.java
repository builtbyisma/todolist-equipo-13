package madstodolist.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class TareaCreadaIaData implements Serializable {

    private static final long serialVersionUID = 1L;

    private TareaData tarea;
    private List<SubtareaData> subtareas = new ArrayList<>();

    public TareaCreadaIaData() {
    }

    public TareaCreadaIaData(TareaData tarea, List<SubtareaData> subtareas) {
        this.tarea = tarea;
        this.subtareas = subtareas != null ? subtareas : new ArrayList<>();
    }

    public TareaData getTarea() {
        return tarea;
    }

    public void setTarea(TareaData tarea) {
        this.tarea = tarea;
    }

    public List<SubtareaData> getSubtareas() {
        return subtareas;
    }

    public void setSubtareas(List<SubtareaData> subtareas) {
        this.subtareas = subtareas != null ? subtareas : new ArrayList<>();
    }
}
