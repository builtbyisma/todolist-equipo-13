package madstodolist.model;

import java.io.Serializable;

public class Subtarea implements Serializable {

    private static final long serialVersionUID = 1L;

    private String titulo;
    private String descripcion;
    private boolean completada;
    private Tarea tarea;

    public Subtarea(Tarea tarea, String titulo, String descripcion) {
        this.tarea = tarea;
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.completada = false;
    }

    public String getTitulo() { return titulo; }
    public String getDescripcion() { return descripcion; }
    public boolean isCompletada() { return completada; }
    public Tarea getTarea() { return tarea; }
}