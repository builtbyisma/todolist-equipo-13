package madstodolist.service;

import madstodolist.dto.FotoPerfilData;
import madstodolist.model.FotoPerfil;
import madstodolist.model.Usuario;
import madstodolist.repository.FotoPerfilRepository;
import madstodolist.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;

@Service
public class FotoPerfilService {

    // Primeros bytes que identifican cada formato de imagen permitido
    private static final byte[] FIRMA_JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] FIRMA_PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    @Autowired
    private FotoPerfilRepository fotoPerfilRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    @Transactional
    public void guardarFoto(Long usuarioId, byte[] contenido) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new FotoPerfilServiceException("El usuario no existe"));
        if (contenido.length > FotoPerfil.MAX_BYTES) {
            throw new FotoPerfilServiceException("La foto no puede superar los 2 MB");
        }
        String tipo = detectarTipo(contenido);
        // Si el usuario ya tiene foto se sustituye por la nueva
        FotoPerfil foto = fotoPerfilRepository.findById(usuarioId)
                .orElseGet(() -> new FotoPerfil(usuario));
        foto.setContenido(contenido);
        foto.setTipo(tipo);
        fotoPerfilRepository.save(foto);
    }

    // Devuelve la foto del usuario, o null si no tiene una personalizada
    @Transactional(readOnly = true)
    public FotoPerfilData obtenerFoto(Long usuarioId) {
        return fotoPerfilRepository.findById(usuarioId)
                .map(foto -> new FotoPerfilData(foto.getContenido(), foto.getTipo()))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public boolean tieneFoto(Long usuarioId) {
        return fotoPerfilRepository.existsById(usuarioId);
    }

    // Si el usuario no tiene foto no hace nada
    @Transactional
    public void eliminarFoto(Long usuarioId) {
        fotoPerfilRepository.findById(usuarioId).ifPresent(fotoPerfilRepository::delete);
    }

    private String detectarTipo(byte[] contenido) {
        if (empiezaPor(contenido, FIRMA_JPG)) return "image/jpeg";
        if (empiezaPor(contenido, FIRMA_PNG)) return "image/png";
        throw new FotoPerfilServiceException("La foto debe ser una imagen JPG o PNG");
    }

    private boolean empiezaPor(byte[] contenido, byte[] firma) {
        return Arrays.equals(Arrays.copyOf(contenido, firma.length), firma);
    }
}
