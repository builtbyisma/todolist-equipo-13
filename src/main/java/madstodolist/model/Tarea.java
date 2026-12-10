package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.ArrayList;

@Entity
@Table(name = "tareas")
public class Tarea implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String ESTADO_PENDIENTE = "Pendiente";
    public static final String ESTADO_EN_PROGRESO = "En progreso";
    public static final String ESTADO_COMPLETADA = "Completada";
    public static final String ESTADO_CANCELADA = "Cancelada";

    public static final List<String> ESTADOS_TABLERO = Collections.unmodifiableList(Arrays.asList(
            ESTADO_PENDIENTE,
            ESTADO_EN_PROGRESO,
            ESTADO_COMPLETADA,
            ESTADO_CANCELADA
    ));

    public static boolean esEstadoValido(String estado) {
        return estado != null && ESTADOS_TABLERO.contains(estado);
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @NotNull
    private String titulo;
    @Column(length = 2000)
    private String descripcion; // Descripción opcional de la tarea
    @NotNull
    private String estado; // Nuevo atributo para el estado de la tarea {Pendiente, En progreso, Completada, Cancelada}
    @NotNull
    private String dificultad; // Nuevo atributo para la dificultad de la tarea {Trivial, Baja, Moderada, Alta, Crítica}
    @NotNull
    private String prioridad; // Nuevo atributo para la prioridad de la tarea {Low, Medium, High, Critical}
    @NotNull
    private Integer duracion; // Nuevo atributo para la duración de la tarea en minutos
    private LocalDate fechaLimite; // Fecha límite opcional de la tarea

    // Relación muchos-a-uno entre tareas y usuario
    @ManyToOne
    // Nombre de la columna en la BD que guarda físicamente
    // el ID del usuario con el que está asociado una tarea
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne
    @JoinColumn(name = "equipo_id")
    private Equipo equipo;

    // La relación es lazy por defecto,
    // es necesario acceder a la lista de subtareas para que se carguen
    @OneToMany(mappedBy = "tarea", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Subtarea> subtareas = new ArrayList<>();

    // Constructor vacío necesario para JPA/Hibernate.
    // No debe usarse desde la aplicación.
    public Tarea() {}

    // Al crear una tarea la asociamos automáticamente a un usuario
    public Tarea(Usuario usuario, String titulo, String estado, String dificultad, String prioridad, Integer duracion) {
        this(usuario, null, titulo, estado, dificultad, prioridad, duracion);
    }

    public Tarea(Usuario usuario, Equipo equipo, String titulo, String estado, String dificultad, String prioridad, Integer duracion) {
        this.titulo = titulo;
        this.estado = estado;
        this.dificultad = dificultad;
        this.prioridad = prioridad;
        this.duracion = duracion;
        this.equipo = equipo;
        setUsuario(usuario); // Esto añadirá la tarea a la lista de tareas del usuario
    }

    @PrePersist
    @PreUpdate
    private void validarUsuarioPersistido() {
        if (usuario != null && usuario.getId() == null) {
            throw new IllegalStateException("La tarea no puede asociarse a un usuario no persistido");
        }
    }

    // Getters y setters básicos

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    // Getters y setters de la relación muchos-a-uno con Usuario

    public Usuario getUsuario() {
        return usuario;
    }

    // Método para establecer la relación con el usuario

    public void setUsuario(Usuario usuario) {
        if (this.usuario == usuario) return;
        Usuario usuarioAnterior = this.usuario;
        this.usuario = usuario;
        if (usuarioAnterior != null) usuarioAnterior.removeTarea(this);
        if (usuario != null) usuario.addTarea(this);
    }

    public Equipo getEquipo() {
        return equipo;
    }

    public void setEquipo(Equipo equipo) {
        this.equipo = equipo;
    }

    public String getEstado() {
        return estado;
    }
    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getDificultad() {
        return dificultad;
    }
    public void setDificultad(String dificultad) {
        this.dificultad = dificultad;
    }

    public String getPrioridad() {
        return prioridad;
    }
    public void setPrioridad(String prioridad) {
        this.prioridad = prioridad;
    }

    // Getters y helper de la relación uno-a-muchos con Subtarea

    public List<Subtarea> getSubtareas() {
        return subtareas;
    }

    // Método helper para añadir una subtarea a la lista
    public void addSubtarea(Subtarea subtarea) {
        if (!subtareas.contains(subtarea)) subtareas.add(subtarea);
    }

    public Integer getDuracion() { return duracion; }
    public void setDuracion(Integer duracion) { this.duracion = duracion;}

    public LocalDate getFechaLimite() { return fechaLimite; }
    public void setFechaLimite(LocalDate fechaLimite) { this.fechaLimite = fechaLimite; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Tarea tarea = (Tarea) o;
        if (id != null && tarea.id != null)
            // Si tenemos los ID, comparamos por ID
            return Objects.equals(id, tarea.id);
        // si no comparamos por campos obligatorios
        return Objects.equals(titulo, tarea.titulo) &&
                Objects.equals(estado, tarea.estado) &&
                Objects.equals(usuario, tarea.usuario);
    }

    @Override
    public int hashCode() {
        return Tarea.class.hashCode();
    }
}
