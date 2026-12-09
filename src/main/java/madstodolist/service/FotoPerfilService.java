package madstodolist.service;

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
        if (!empiezaPor(contenido, FIRMA_JPG) && !empiezaPor(contenido, FIRMA_PNG)) {
            throw new FotoPerfilServiceException("La foto debe ser una imagen JPG o PNG");
        }
        // Si el usuario ya tiene foto se sustituye su contenido
        FotoPerfil foto = fotoPerfilRepository.findById(usuarioId)
                .orElseGet(() -> new FotoPerfil(usuario, contenido));
        foto.setContenido(contenido);
        fotoPerfilRepository.save(foto);
    }

    private boolean empiezaPor(byte[] contenido, byte[] firma) {
        return Arrays.equals(Arrays.copyOf(contenido, firma.length), firma);
    }
}
