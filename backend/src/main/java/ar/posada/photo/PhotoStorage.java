package ar.posada.photo;

/** Dónde se guardan los archivos. La base solo guarda la URL y la clave para borrarlos. */
public interface PhotoStorage {

    record StoredPhoto(String url, String key) {
    }

    StoredPhoto save(byte[] bytes, ImageType type);

    /** Borrar algo que ya no está no es un error. */
    void delete(String key);
}
