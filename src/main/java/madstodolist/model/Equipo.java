package madstodolist.model;

import javax.persistence.Entity;
import javax.persistence.CascadeType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "equipos")
public class Equipo implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombre;

    @OneToMany(mappedBy = "equipo", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EquipoUsuario> roles = new ArrayList<>();

    public Equipo() {
    }

    public Equipo(String nombre) {
        this.nombre = nombre;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public Set<Usuario> getUsuarios() {
        return roles.stream()
                .map(EquipoUsuario::getUsuario)
                .collect(Collectors.toCollection(HashSet::new));
    }

    public void addUsuario(Usuario usuario) {
        addUsuario(usuario, RolEquipo.COLABORADOR);
    }

    public void addUsuario(Usuario usuario, RolEquipo rol) {
        Objects.requireNonNull(usuario);
        Objects.requireNonNull(rol);
        if (buscarRol(usuario) != null) return;
        comprobarPropietarioUnico(usuario, rol);

        EquipoUsuario rolUsuario = new EquipoUsuario(this, usuario, rol);
        roles.add(rolUsuario);
        usuario.addRol(rolUsuario);
    }

    public void removeUsuario(Usuario usuario) {
        EquipoUsuario rolUsuario = buscarRol(usuario);
        if (rolUsuario != null) {
            roles.remove(rolUsuario);
            usuario.removeRol(rolUsuario);
        }
    }

    public RolEquipo getRolUsuario(Usuario usuario) {
        EquipoUsuario rolUsuario = buscarRol(usuario);
        return rolUsuario == null ? null : rolUsuario.getRol();
    }

    public void setRolUsuario(Usuario usuario, RolEquipo rol) {
        Objects.requireNonNull(rol);
        EquipoUsuario rolUsuario = buscarRol(usuario);
        if (rolUsuario == null) {
            throw new IllegalArgumentException("El usuario no pertenece al equipo");
        }
        comprobarPropietarioUnico(usuario, rol);
        rolUsuario.setRol(rol);
    }

    private void comprobarPropietarioUnico(Usuario usuario, RolEquipo rol) {
        if (rol == RolEquipo.PROPIETARIO && roles.stream()
                .anyMatch(rolUsuario -> rolUsuario.getRol() == RolEquipo.PROPIETARIO
                        && !rolUsuario.getUsuario().equals(usuario))) {
            throw new IllegalStateException("El equipo ya tiene un propietario");
        }
    }

    private EquipoUsuario buscarRol(Usuario usuario) {
        return roles.stream()
                .filter(rol -> rol.getUsuario().equals(usuario))
                .findFirst()
                .orElse(null);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Equipo equipo = (Equipo) o;
        if (id != null && equipo.id != null)
            return Objects.equals(id, equipo.id);
        return Objects.equals(nombre, equipo.nombre);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nombre);
    }
}
