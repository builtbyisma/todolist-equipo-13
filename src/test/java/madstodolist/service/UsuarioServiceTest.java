package madstodolist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.sql.Date;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import madstodolist.dto.UsuarioData;
import madstodolist.dto.TareaData;
import madstodolist.dto.EquipoData;
import madstodolist.model.RolEquipo;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class UsuarioServiceTest {

    @Autowired
    private UsuarioService usuarioService;
    @Autowired
    private TareaService tareaService;
    @Autowired
    private EquipoService equipoService;

    // Método para inicializar los datos de prueba en la BD
    // Devuelve el identificador del usuario de la BD
    Long addUsuarioBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setNombre("Usuario Ejemplo");
        usuario.setPassword("123");
        UsuarioData nuevoUsuario = usuarioService.registrar(usuario);
        return nuevoUsuario.getId();
    }

    @Test
    public void bloqueoSePersisteYPermiteHabilitarDeNuevoSinAfectarAOtrosUsuarios() {
        Long usuarioId = addUsuarioBD();
        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua.es");
        otro.setPassword("456");
        otro = usuarioService.registrar(otro);
        assertThat(otro.isBloqueado()).isFalse();
        assertThat(usuarioService.findById(usuarioId).isBloqueado()).isFalse();

        assertThat(usuarioService.cambiarBloqueo(usuarioId, true).isBloqueado()).isTrue();
        assertThat(usuarioService.findById(usuarioId).isBloqueado()).isTrue();
        assertThat(usuarioService.findByEmail("user@ua").isBloqueado()).isTrue();
        assertThat(usuarioService.findAll()).extracting("id", "bloqueado")
                .containsExactlyInAnyOrder(tuple(usuarioId, true), tuple(otro.getId(), false));

        assertThat(usuarioService.cambiarBloqueo(usuarioId, false).isBloqueado()).isFalse();
        UsuarioData habilitado = usuarioService.findById(usuarioId);
        assertThat(habilitado.isBloqueado()).isFalse();
        assertThat(habilitado.getEmail()).isEqualTo("user@ua");
        assertThat(habilitado.getNombre()).isEqualTo("Usuario Ejemplo");
        assertThat(habilitado.getPassword()).isEqualTo("123");
        assertThat(usuarioService.findById(otro.getId()).isBloqueado()).isFalse();
    }

    @Test
    public void cambiarBloqueoDeUsuarioInexistenteDevuelveErrorSinCrearUsuarios() {
        for (boolean bloqueado : new boolean[]{true, false}) {
            assertThatThrownBy(() -> usuarioService.cambiarBloqueo(Long.MAX_VALUE, bloqueado))
                    .isInstanceOf(UsuarioServiceException.class)
                    .hasMessage("El usuario no existe");
        }
        assertThat(usuarioService.findAll()).isEmpty();
    }

    @Test
    public void loginRechazaUsuarioBloqueadoYPermiteAccesoTrasHabilitarlo() {
        Long usuarioId = addUsuarioBD();
        assertThat(usuarioService.login("user@ua", "123")).isEqualTo(UsuarioService.LoginStatus.LOGIN_OK);

        usuarioService.cambiarBloqueo(usuarioId, true);
        assertThat(usuarioService.login("user@ua", "123")).isEqualTo(UsuarioService.LoginStatus.USER_BLOCKED);
        assertThat(usuarioService.login("user@ua", "incorrecta")).isEqualTo(UsuarioService.LoginStatus.ERROR_PASSWORD);
        assertThat(usuarioService.login("inexistente@ua.es", "123")).isEqualTo(UsuarioService.LoginStatus.USER_NOT_FOUND);

        usuarioService.cambiarBloqueo(usuarioId, false);
        assertThat(usuarioService.login("user@ua", "123")).isEqualTo(UsuarioService.LoginStatus.LOGIN_OK);
    }

    @Test
    public void registroAdministradorPersisteRolYPermiteUsuariosNormales() {
        assertThat(usuarioService.existeAdministrador()).isFalse();
        Long usuarioId = addUsuarioBD();
        assertThat(usuarioService.findById(usuarioId).isAdministrador()).isFalse();
        assertThat(usuarioService.existeAdministrador()).isFalse();

        UsuarioData administrador = new UsuarioData();
        administrador.setEmail("admin@ua.es");
        administrador.setPassword("123");
        administrador.setAdministrador(true);
        UsuarioData registrado = usuarioService.registrar(administrador);

        assertThat(registrado.isAdministrador()).isTrue();
        assertThat(usuarioService.findById(registrado.getId()).isAdministrador()).isTrue();
        assertThat(usuarioService.findByEmail("admin@ua.es").isAdministrador()).isTrue();
        assertThat(usuarioService.existeAdministrador()).isTrue();

        UsuarioData normal = new UsuarioData();
        normal.setEmail("normal@ua.es");
        normal.setPassword("456");
        assertThat(usuarioService.registrar(normal).isAdministrador()).isFalse();
        assertThat(usuarioService.findAll()).hasSize(3);
    }

    @Test
    public void registroSegundoAdministradorSeRechazaSinCrearUsuario() {
        UsuarioData primero = new UsuarioData();
        primero.setEmail("admin@ua.es");
        primero.setPassword("123");
        primero.setAdministrador(true);
        usuarioService.registrar(primero);

        UsuarioData segundo = new UsuarioData();
        segundo.setEmail("otro.admin@ua.es");
        segundo.setPassword("456");
        segundo.setAdministrador(true);

        assertThatThrownBy(() -> usuarioService.registrar(segundo))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessage("Ya existe un usuario administrador");
        assertThat(usuarioService.findByEmail(segundo.getEmail())).isNull();
        assertThat(usuarioService.findAll()).hasSize(1);
    }

    @Test
    public void servicioListadoUsuariosDevuelveIdentificadoresYCorreos() {
        // GIVEN
        Long primerUsuarioId = addUsuarioBD();
        UsuarioData segundoUsuario = new UsuarioData();
        segundoUsuario.setEmail("otra.persona@ua");
        segundoUsuario.setPassword("456");
        UsuarioData segundoUsuarioRegistrado = usuarioService.registrar(segundoUsuario);

        // WHEN
        List<UsuarioData> usuarios = usuarioService.findAll();

        // THEN
        assertThat(usuarios).extracting("id", "email")
                .containsExactlyInAnyOrder(
                        tuple(primerUsuarioId, "user@ua"),
                        tuple(segundoUsuarioRegistrado.getId(), "otra.persona@ua"));
    }

    @Test
    public void servicioListadoUsuariosSinUsuariosDevuelveListaVacia() {
        assertThat(usuarioService.findAll()).isEmpty();
    }

    @Test
    public void servicioLoginUsuario() {
        // GIVEN
        // Un usuario en la BD

        addUsuarioBD();

        // WHEN
        // intentamos logear un usuario y contraseña correctos
        UsuarioService.LoginStatus loginStatus1 = usuarioService.login("user@ua", "123");

        // intentamos logear un usuario correcto, con una contraseña incorrecta
        UsuarioService.LoginStatus loginStatus2 = usuarioService.login("user@ua", "000");

        // intentamos logear un usuario que no existe,
        UsuarioService.LoginStatus loginStatus3 = usuarioService.login("pepito.perez@gmail.com", "12345678");

        // THEN

        // el valor devuelto por el primer login es LOGIN_OK,
        assertThat(loginStatus1).isEqualTo(UsuarioService.LoginStatus.LOGIN_OK);

        // el valor devuelto por el segundo login es ERROR_PASSWORD,
        assertThat(loginStatus2).isEqualTo(UsuarioService.LoginStatus.ERROR_PASSWORD);

        // y el valor devuelto por el tercer login es USER_NOT_FOUND.
        assertThat(loginStatus3).isEqualTo(UsuarioService.LoginStatus.USER_NOT_FOUND);
    }

    @Test
    public void servicioRegistroUsuario() {
        // WHEN
        // Registramos un usuario con un e-mail no existente en la base de datos,

        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario.prueba2@gmail.com");
        usuario.setPassword("12345678");

        usuarioService.registrar(usuario);

        // THEN
        // el usuario se añade correctamente al sistema.

        UsuarioData usuarioBaseDatos = usuarioService.findByEmail("usuario.prueba2@gmail.com");
        assertThat(usuarioBaseDatos).isNotNull();
        assertThat(usuarioBaseDatos.getEmail()).isEqualTo("usuario.prueba2@gmail.com");
    }

    @Test
    public void servicioRegistroUsuarioExcepcionConNullPassword() {
        // WHEN, THEN
        // Si intentamos registrar un usuario con un password null,
        // se produce una excepción de tipo UsuarioServiceException

        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario.prueba@gmail.com");

        Assertions.assertThrows(UsuarioServiceException.class, () -> {
            usuarioService.registrar(usuario);
        });
    }


    @Test
    public void servicioRegistroUsuarioExcepcionConEmailRepetido() {
        // GIVEN
        // Un usuario en la BD

        addUsuarioBD();

        // THEN
        // Si registramos un usuario con un e-mail ya existente en la base de datos,
        // , se produce una excepción de tipo UsuarioServiceException

        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("12345678");

        Assertions.assertThrows(UsuarioServiceException.class, () -> {
            usuarioService.registrar(usuario);
        });
    }

    @Test
    public void servicioRegistroUsuarioDevuelveUsuarioConId() {

        // WHEN
        // Si registramos en el sistema un usuario con un e-mail no existente en la base de datos,
        // y un password no nulo,

        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("usuario.prueba@gmail.com");
        usuario.setPassword("12345678");

        UsuarioData usuarioNuevo = usuarioService.registrar(usuario);

        // THEN
        // se actualiza el identificador del usuario

        assertThat(usuarioNuevo.getId()).isNotNull();

        // con el identificador que se ha guardado en la BD.

        UsuarioData usuarioBD = usuarioService.findById(usuarioNuevo.getId());
        assertThat(usuarioBD).isEqualTo(usuarioNuevo);
    }

    @Test
    public void servicioConsultaUsuarioDevuelveUsuario() {
        // GIVEN
        // Un usuario en la BD

        Long usuarioId = addUsuarioBD();

        // WHEN
        // recuperamos un usuario usando su e-mail,

        UsuarioData usuario = usuarioService.findByEmail("user@ua");

        // THEN
        // el usuario obtenido es el correcto.

        assertThat(usuario.getId()).isEqualTo(usuarioId);
        assertThat(usuario.getEmail()).isEqualTo("user@ua");
        assertThat(usuario.getNombre()).isEqualTo("Usuario Ejemplo");
    }

    @Test
    //AM
    public void consultarPerfilDevuelveDatosSinPassword() {
        // GIVEN
        // Un usuario en la BD

        Long usuarioId = addUsuarioBD();

        // WHEN
        // Consultamos el perfil del usuario mediante su ID

        UsuarioData perfil = usuarioService.consultarPerfil(usuarioId);

        // THEN
        //El perfil contiene los datos correctos y no incluye la contraseña

        assertThat(perfil.getId()).isEqualTo(usuarioId);
        assertThat(perfil.getEmail()).isEqualTo("user@ua");
        assertThat(perfil.getNombre()).isEqualTo("Usuario Ejemplo");
        assertThat(perfil.getPassword()).isNull();
        assertThat(usuarioService.findById(usuarioId).getPassword())
        .isEqualTo("123");
    }

    @Test
    //AM
    public void consultarPerfilUsuarioInexistenteDevuelveNull() {
        // WHEN
        // Consultamos el perfil de un usuario con un ID inexistente
        UsuarioData perfil = usuarioService.consultarPerfil(Long.MAX_VALUE);

        // THEN
        // El perfil obtenido es null
        assertThat(perfil).isNull();
    }

    @Test
    //AM 
    public void consultarPerfilConCamposOpcionalesVacios() {
        // GIVEN
        // Un usuario en la BD con los campos opcionales vacios
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("sin.datos@ua.es");
        usuario.setPassword("123");

        Long usuarioId = usuarioService.registrar(usuario).getId();

        // WHEN
        // Consultamos el perfil del usuario mediante su ID
        UsuarioData perfil = usuarioService.consultarPerfil(usuarioId);

        // THEN
        // El perfil mantiene los campos opcionales vacios y no incluye la contraseña
        assertThat(perfil.getId()).isEqualTo(usuarioId);
        assertThat(perfil.getEmail()).isEqualTo("sin.datos@ua.es");
        assertThat(perfil.getNombre()).isNull();
        assertThat(perfil.getFechaNacimiento()).isNull();
        assertThat(perfil.getPassword()).isNull();
    }

    @Test
    // AM
    public void modificarDatosUsuarioActualizaNombreSinAlterarCamposProtegidos() {
        // GIVEN
        // Un usuario en la BD y cambios en su nombre y campos protegidos.

        Long usuarioId = addUsuarioBD();

        UsuarioData cambios = new UsuarioData();
        cambios.setId(Long.MAX_VALUE);
        cambios.setEmail("user@ua");
        cambios.setNombre("Nombre actualizado");
        cambios.setPassword("password-no-permitida");
        cambios.setAdministrador(true);
        cambios.setBloqueado(true);

        // WHEN
        // Modificamos los datos del usuario.
        UsuarioData resultado =
                usuarioService.modificarDatosUsuario(usuarioId, cambios);

        // THEN
        // Se actualiza el nombre sin modificar los campos protegidos.
        UsuarioData usuarioBD = usuarioService.findById(usuarioId);

        assertThat(resultado.getNombre()).isEqualTo("Nombre actualizado");
        assertThat(resultado.getPassword()).isNull();

        assertThat(usuarioBD.getId()).isEqualTo(usuarioId);
        assertThat(usuarioBD.getNombre()).isEqualTo("Nombre actualizado");
        assertThat(usuarioBD.getEmail()).isEqualTo("user@ua");
        assertThat(usuarioBD.getPassword()).isEqualTo("123");
        assertThat(usuarioBD.isAdministrador()).isFalse();
        assertThat(usuarioBD.isBloqueado()).isFalse();
    }

    @Test
    //AM
    public void modificarDatosUsuarioInexistenteDevuelveError() {
        // GIVEN
        // Unos cambios para un usuario inexistente en la BD.
        UsuarioData cambios = new UsuarioData();
        cambios.setNombre("Nuevo nombre");

        // WHEN, THEN
        // La modificación lanza una excepción y la BD permanece vacía.
        assertThatThrownBy(() ->
                usuarioService.modificarDatosUsuario(Long.MAX_VALUE, cambios))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessage("El usuario no existe");

        assertThat(usuarioService.findAll()).isEmpty();
    }

    @Test
    public void modificarDatosUsuarioActualizaFechaNacimiento() {
        // GIVEN
        Long usuarioId = addUsuarioBD();

        Date nuevaFecha = Date.valueOf("2003-05-15");

        UsuarioData cambios = new UsuarioData();
        cambios.setNombre("Usuario Ejemplo");
        cambios.setEmail("user@ua");
        cambios.setFechaNacimiento(nuevaFecha);

        // WHEN
        UsuarioData resultado =
                usuarioService.modificarDatosUsuario(usuarioId, cambios);

        // THEN
        assertThat(resultado.getFechaNacimiento())
                .isEqualTo(nuevaFecha);

        UsuarioData usuarioBD = usuarioService.findById(usuarioId);

        assertThat(usuarioBD.getFechaNacimiento())
                .isEqualTo(nuevaFecha);

        assertThat(usuarioBD.getNombre())
                .isEqualTo("Usuario Ejemplo");
    }

    @Test
    public void modificarDatosUsuarioActualizaEmail() {
        // GIVEN
        Long usuarioId = addUsuarioBD();

        UsuarioData cambios = new UsuarioData();
        cambios.setNombre("Usuario Ejemplo");
        cambios.setEmail("nuevo@ua.es");

        // WHEN
        UsuarioData resultado =
                usuarioService.modificarDatosUsuario(usuarioId, cambios);

        // THEN
        assertThat(resultado.getEmail()).isEqualTo("nuevo@ua.es");
        assertThat(resultado.getPassword()).isNull();

        // El correo anterior deja de estar registrado
        assertThat(usuarioService.findByEmail("user@ua")).isNull();

        // El nuevo correo identifica al mismo usuario
        UsuarioData usuarioBD =
                usuarioService.findByEmail("nuevo@ua.es");

        assertThat(usuarioBD).isNotNull();
        assertThat(usuarioBD.getId()).isEqualTo(usuarioId);
        assertThat(usuarioBD.getPassword()).isEqualTo("123");

        // Puede iniciar sesión con el nuevo correo
        assertThat(usuarioService.login("nuevo@ua.es", "123"))
                .isEqualTo(UsuarioService.LoginStatus.LOGIN_OK);
    }

    @Test
    public void modificarDatosUsuarioRechazaEmailDuplicado() {
        // GIVEN
        Long usuarioId = addUsuarioBD();

        UsuarioData segundoUsuario = new UsuarioData();
        segundoUsuario.setEmail("otro@ua.es");
        segundoUsuario.setPassword("456");

        Long segundoId = usuarioService.registrar(segundoUsuario).getId();

        UsuarioData cambios = new UsuarioData();
        cambios.setNombre("Nombre actualizado");
        cambios.setEmail("otro@ua.es");

        // WHEN, THEN
        assertThatThrownBy(() ->
                usuarioService.modificarDatosUsuario(usuarioId, cambios))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessage("El usuario otro@ua.es ya está registrado");

        // Ninguna cuenta debe modificarse
        UsuarioData primero = usuarioService.findById(usuarioId);
        UsuarioData segundo = usuarioService.findById(segundoId);

        assertThat(primero.getEmail()).isEqualTo("user@ua");
        assertThat(primero.getNombre()).isEqualTo("Usuario Ejemplo");
        assertThat(segundo.getEmail()).isEqualTo("otro@ua.es");
        assertThat(usuarioService.findAll()).hasSize(2);
    }

    @Test
    public void modificarDatosUsuarioRechazaEmailNulo() {
        // GIVEN
        Long usuarioId = addUsuarioBD();

        UsuarioData cambios = new UsuarioData();
        cambios.setNombre("Nombre actualizado");
        cambios.setEmail(null);

        // WHEN, THEN
        assertThatThrownBy(() ->
                usuarioService.modificarDatosUsuario(usuarioId, cambios))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessage("El usuario no tiene email");

        // Comprobar que los datos originales no cambian
        UsuarioData usuarioBD = usuarioService.findById(usuarioId);

        assertThat(usuarioBD.getEmail()).isEqualTo("user@ua");
        assertThat(usuarioBD.getNombre()).isEqualTo("Usuario Ejemplo");
    }

    @Test
    public void modificarDatosUsuarioRechazaEmailVacio() {
        // GIVEN
        Long usuarioId = addUsuarioBD();

        UsuarioData cambios = new UsuarioData();
        cambios.setNombre("Nombre actualizado");
        cambios.setEmail("");

        // WHEN, THEN
        assertThatThrownBy(() ->
                usuarioService.modificarDatosUsuario(usuarioId, cambios))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessage("El usuario no tiene email");

        // Comprobar que los datos originales no cambian
        UsuarioData usuarioBD = usuarioService.findById(usuarioId);

        assertThat(usuarioBD.getEmail()).isEqualTo("user@ua");
        assertThat(usuarioBD.getNombre()).isEqualTo("Usuario Ejemplo");
    }

    @Test
    public void modificarDatosUsuarioRechazaEmailConEspacios() {
        // GIVEN
        Long usuarioId = addUsuarioBD();

        UsuarioData cambios = new UsuarioData();
        cambios.setNombre("Nombre actualizado");
        cambios.setEmail("   ");

        // WHEN, THEN
        assertThatThrownBy(() ->
                usuarioService.modificarDatosUsuario(usuarioId, cambios))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessage("El usuario no tiene email");

        // Comprobar que los datos originales permanecen intactos
        UsuarioData usuarioBD = usuarioService.findById(usuarioId);

        assertThat(usuarioBD.getEmail()).isEqualTo("user@ua");
        assertThat(usuarioBD.getNombre()).isEqualTo("Usuario Ejemplo");
    }

    @Test
    public void modificarDatosUsuarioSinCambiosConservaDatos() {
        // GIVEN
        Long usuarioId = addUsuarioBD();
        UsuarioData cambios = usuarioService.findById(usuarioId);

        // WHEN
        UsuarioData resultado =
                usuarioService.modificarDatosUsuario(usuarioId, cambios);

        // THEN
        assertThat(resultado.getId()).isEqualTo(usuarioId);
        assertThat(resultado.getEmail()).isEqualTo("user@ua");
        assertThat(resultado.getNombre()).isEqualTo("Usuario Ejemplo");
        assertThat(resultado.getPassword()).isNull();

        // Comprobar los datos persistidos
        UsuarioData usuarioBD = usuarioService.findById(usuarioId);

        assertThat(usuarioBD.getId()).isEqualTo(usuarioId);
        assertThat(usuarioBD.getEmail()).isEqualTo("user@ua");
        assertThat(usuarioBD.getNombre()).isEqualTo("Usuario Ejemplo");
        assertThat(usuarioBD.getPassword()).isEqualTo("123");
        assertThat(usuarioBD.isAdministrador()).isFalse();
        assertThat(usuarioBD.isBloqueado()).isFalse();
    }

    @Test
    public void eliminarCuentaSinTareasNiEquipos() {
        // GIVEN
        Long usuarioId = addUsuarioBD();

        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua.es");
        otro.setPassword("456");
        Long otroId = usuarioService.registrar(otro).getId();

        // WHEN
        usuarioService.eliminarCuenta(usuarioId);

        // THEN
        assertThat(usuarioService.findById(usuarioId)).isNull();
        assertThat(usuarioService.findByEmail("user@ua")).isNull();

        // El otro usuario no se elimina
        assertThat(usuarioService.findById(otroId)).isNotNull();
        assertThat(usuarioService.findAll()).hasSize(1);
    }

    @Test
    public void eliminarCuentaUsuarioInexistente() {
        // GIVEN
        Long usuarioId = Long.MAX_VALUE;

        // WHEN, THEN
        assertThatThrownBy(() ->
                usuarioService.eliminarCuenta(usuarioId))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessage("El usuario no existe");

        // No se ha modificado la base de datos
        assertThat(usuarioService.findAll()).isEmpty();
    }

    @Test
    public void eliminarCuentaConTareasPersonales() {
        // GIVEN
        Long usuarioId = addUsuarioBD();

        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua.es");
        otro.setPassword("456");
        Long otroId = usuarioService.registrar(otro).getId();

        // Dos tareas del usuario que eliminaremos
        TareaData tarea1 = tareaService.nuevaTareaUsuario(
                usuarioId, "Lavar coche", "Pendiente", "Trivial", "Low", 0);

        TareaData tarea2 = tareaService.nuevaTareaUsuario(
                usuarioId, "Comprar comida", "Completada", "Trivial", "Low", 0);

        // Una tarea de otro usuario
        TareaData tareaOtro = tareaService.nuevaTareaUsuario(
                otroId, "Estudiar MADS", "Pendiente", "Trivial", "Low", 0);

        // WHEN
        usuarioService.eliminarCuenta(usuarioId);

        // THEN
        assertThat(usuarioService.findById(usuarioId)).isNull();

        // Las tareas del usuario eliminado desaparecen
        assertThat(tareaService.findById(tarea1.getId())).isNull();
        assertThat(tareaService.findById(tarea2.getId())).isNull();

        // El otro usuario y su tarea permanecen
        assertThat(usuarioService.findById(otroId)).isNotNull();
        assertThat(tareaService.findById(tareaOtro.getId()))
                .isNotNull();

        assertThat(tareaService.allTareasUsuario(otroId))
                .extracting(TareaData::getId)
                .containsExactly(tareaOtro.getId());
    }

    @Test
    public void eliminarCuentaMiembroDeEquipoConservaEquipo() {
        // GIVEN
        Long propietarioId = addUsuarioBD();

        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua.es");
        miembro.setPassword("456");
        Long miembroId = usuarioService.registrar(miembro).getId();

        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua.es");
        otro.setPassword("789");
        Long otroId = usuarioService.registrar(otro).getId();

        // Creamos el equipo y añadimos los miembros
        EquipoData equipo = equipoService.crearEquipo(
                "Equipo de prueba", propietarioId);

        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembroId);
        equipoService.añadirUsuarioAEquipo(equipo.getId(), otroId);

        // WHEN
        usuarioService.eliminarCuenta(miembroId);

        // THEN
        // La cuenta eliminada ya no existe
        assertThat(usuarioService.findById(miembroId)).isNull();

        // El equipo sigue existiendo
        assertThat(equipoService.recuperarEquipo(equipo.getId()))
                .isNotNull();

        // Permanecen el propietario y el otro miembro
        assertThat(equipoService.usuariosEquipo(equipo.getId()))
                .extracting(UsuarioData::getId)
                .containsExactlyInAnyOrder(propietarioId, otroId);

        // Se conservan los roles
        assertThat(equipoService.obtenerRolUsuario(
                equipo.getId(), propietarioId))
                .isEqualTo(RolEquipo.PROPIETARIO);

        assertThat(equipoService.obtenerRolUsuario(
                equipo.getId(), otroId))
                .isEqualTo(RolEquipo.COLABORADOR);
    }

    @Test
    public void eliminarCuentaPropietarioDeEquipoSeRechaza() {
        // GIVEN
        Long propietarioId = addUsuarioBD();

        UsuarioData miembro = new UsuarioData();
        miembro.setEmail("miembro@ua.es");
        miembro.setPassword("456");

        Long miembroId = usuarioService.registrar(miembro).getId();

        EquipoData equipo = equipoService.crearEquipo(
                "Equipo de prueba", propietarioId);

        equipoService.añadirUsuarioAEquipo(equipo.getId(), miembroId);

        // WHEN, THEN
        assertThatThrownBy(() ->
                usuarioService.eliminarCuenta(propietarioId))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessage(
                    "No se puede eliminar la cuenta mientras sea propietario de un equipo");

        // El propietario sigue existiendo
        assertThat(usuarioService.findById(propietarioId))
                .isNotNull();

        // El equipo sigue existiendo
        assertThat(equipoService.recuperarEquipo(equipo.getId()))
                .isNotNull();

        // Se conserva la propiedad
        assertThat(equipoService.obtenerRolUsuario(
                equipo.getId(), propietarioId))
                .isEqualTo(RolEquipo.PROPIETARIO);

        // Ambos usuarios siguen perteneciendo al equipo
        assertThat(equipoService.usuariosEquipo(equipo.getId()))
                .extracting(UsuarioData::getId)
                .containsExactlyInAnyOrder(propietarioId, miembroId);
    }

    @Test
    public void eliminarCuentaDespuesDeTransferirPropiedad() {
        // GIVEN
        Long propietarioId = addUsuarioBD();

        UsuarioData nuevo = new UsuarioData();
        nuevo.setEmail("nuevo@ua.es");
        nuevo.setPassword("456");
        Long nuevoPropietarioId =
                usuarioService.registrar(nuevo).getId();

        EquipoData equipo = equipoService.crearEquipo(
                "Equipo de prueba", propietarioId);

        equipoService.añadirUsuarioAEquipo(
                equipo.getId(), nuevoPropietarioId);

        equipoService.transferirPropiedad(
                equipo.getId(), propietarioId, nuevoPropietarioId);

        // Comprobar que la propiedad se ha transferido
        assertThat(equipoService.obtenerRolUsuario(
                equipo.getId(), nuevoPropietarioId))
                .isEqualTo(RolEquipo.PROPIETARIO);

        // WHEN
        usuarioService.eliminarCuenta(propietarioId);

        // THEN
        assertThat(usuarioService.findById(propietarioId))
                .isNull();

        assertThat(usuarioService.findById(nuevoPropietarioId))
                .isNotNull();

        assertThat(equipoService.recuperarEquipo(equipo.getId()))
                .isNotNull();

        assertThat(equipoService.obtenerRolUsuario(
                equipo.getId(), nuevoPropietarioId))
                .isEqualTo(RolEquipo.PROPIETARIO);

        assertThat(equipoService.usuariosEquipo(equipo.getId()))
                .extracting(UsuarioData::getId)
                .containsExactly(nuevoPropietarioId);
    }

    @Test
    public void eliminarCuentaConTareasEquipoSeRechaza() {
        // GIVEN
        Long propietarioId = addUsuarioBD();

        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua.es");
        coordinador.setPassword("456");
        Long coordinadorId =
                usuarioService.registrar(coordinador).getId();

        EquipoData equipo = equipoService.crearEquipo(
                "Equipo de prueba", propietarioId);

        equipoService.añadirUsuarioAEquipo(
                equipo.getId(), coordinadorId);

        equipoService.asignarRolCoordinador(
                equipo.getId(), propietarioId, coordinadorId);

        // Crear una tarea de equipo
        TareaData tareaEquipo = tareaService.nuevaTareaEquipo(
                equipo.getId(), coordinadorId,
                "Preparar entrega", "Pendiente", "Trivial", "Low", 0);

        // Crear también una tarea personal
        TareaData tareaPersonal = tareaService.nuevaTareaUsuario(
                coordinadorId, "Estudiar MADS", "Pendiente", "Trivial", "Low", 0);

        // WHEN, THEN
        assertThatThrownBy(() ->
                usuarioService.eliminarCuenta(coordinadorId))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessage(
                    "No se puede eliminar la cuenta mientras tenga tareas de equipo");

        // La cuenta sigue existiendo
        assertThat(usuarioService.findById(coordinadorId))
                .isNotNull();

        // Ninguna tarea se ha eliminado
        assertThat(tareaService.findById(tareaEquipo.getId()))
                .isNotNull();

        assertThat(tareaService.findById(tareaPersonal.getId()))
                .isNotNull();

        // El equipo conserva sus miembros y roles
        assertThat(equipoService.obtenerRolUsuario(
                equipo.getId(), propietarioId))
                .isEqualTo(RolEquipo.PROPIETARIO);

        assertThat(equipoService.obtenerRolUsuario(
                equipo.getId(), coordinadorId))
                .isEqualTo(RolEquipo.COORDINADOR);
    }

    @Test
    public void eliminarCuentaTrasEliminarTareasEquipo() {
        // GIVEN
        Long propietarioId = addUsuarioBD();

        UsuarioData coordinador = new UsuarioData();
        coordinador.setEmail("coordinador@ua.es");
        coordinador.setPassword("456");
        Long coordinadorId = usuarioService.registrar(coordinador).getId();

        EquipoData equipo = equipoService.crearEquipo(
                "Equipo de prueba", propietarioId);

        equipoService.añadirUsuarioAEquipo(
                equipo.getId(), coordinadorId);

        equipoService.asignarRolCoordinador(
                equipo.getId(), propietarioId, coordinadorId);

        // Tarea creada por el coordinador
        TareaData tareaCoordinador = tareaService.nuevaTareaEquipo(
                equipo.getId(), coordinadorId,
                "Preparar entrega", "Pendiente", "Trivial", "Low", 0);

        // Tarea del propietario que debe conservarse
        TareaData tareaPropietario = tareaService.nuevaTareaEquipo(
                equipo.getId(), propietarioId,
                "Revisar entrega", "Pendiente", "Trivial", "Low", 0);

        // Eliminamos la tarea que impedía borrar la cuenta
        tareaService.eliminarTareaEquipo(
                equipo.getId(), propietarioId, tareaCoordinador.getId());

        // WHEN
        usuarioService.eliminarCuenta(coordinadorId);

        // THEN
        assertThat(usuarioService.findById(coordinadorId)).isNull();

        // El equipo y el propietario permanecen
        assertThat(equipoService.recuperarEquipo(equipo.getId()))
                .isNotNull();

        assertThat(usuarioService.findById(propietarioId))
                .isNotNull();

        assertThat(equipoService.obtenerRolUsuario(
                equipo.getId(), propietarioId))
                .isEqualTo(RolEquipo.PROPIETARIO);

        // Solo permanece el propietario como miembro
        assertThat(equipoService.usuariosEquipo(equipo.getId()))
                .extracting(UsuarioData::getId)
                .containsExactly(propietarioId);

        // La tarea eliminada no existe
        assertThat(tareaService.findById(tareaCoordinador.getId()))
                .isNull();

        // La tarea del propietario sigue existiendo
        assertThat(tareaService.findById(tareaPropietario.getId()))
                .isNotNull();
    }
}
