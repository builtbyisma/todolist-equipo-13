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
}