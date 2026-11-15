package madstodolist.model;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.Id;
import javax.persistence.IdClass;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import java.io.Serializable;

@Entity
@Table(name = "equipo_usuario")
@IdClass(EquipoUsuarioId.class)
public class EquipoUsuario implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fk_equipo")
    private Equipo equipo;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fk_usuario")
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(name = "rol", nullable = false)
    private RolEquipo rol;

    public EquipoUsuario() {
    }

    public EquipoUsuario(Equipo equipo, Usuario usuario, RolEquipo rol) {
        this.equipo = equipo;
        this.usuario = usuario;
        this.rol = rol;
    }

    public Equipo getEquipo() {
        return equipo;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public RolEquipo getRol() {
        return rol;
    }

    public void setRol(RolEquipo rol) {
        this.rol = rol;
    }
}
