package madstodolist.dto;

public class ProgresoSubtareasData {

    private final int total;
    private final int completadas;

    public ProgresoSubtareasData(int total, int completadas) {
        this.total = total;
        this.completadas = completadas;
    }

    public int getTotal() { return total; }
    public int getCompletadas() { return completadas; }
     
    // Porcentaje entero redondeado; 0 si la tarea no tiene subtareas
    public int getPorcentaje() {
        if (total == 0) return 0;
        return Math.round(completadas * 100f / total);
    }
}