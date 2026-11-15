package madstodolist.model;

import java.io.Serializable;
import java.util.Objects;

public class EquipoUsuarioId implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long equipo;
    private Long usuario;

    public EquipoUsuarioId() {
    }

    public EquipoUsuarioId(Long equipo, Long usuario) {
        this.equipo = equipo;
        this.usuario = usuario;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EquipoUsuarioId that = (EquipoUsuarioId) o;
        return Objects.equals(equipo, that.equipo) && Objects.equals(usuario, that.usuario);
    }

    @Override
    public int hashCode() {
        return Objects.hash(equipo, usuario);
    }
}
