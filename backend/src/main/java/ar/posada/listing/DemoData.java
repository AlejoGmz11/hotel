package ar.posada.listing;

import ar.posada.user.Role;
import ar.posada.user.User;
import ar.posada.user.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Datos de muestra para ver la app con contenido. Las fotos son ilustraciones del frontend. */
@Component
@ConditionalOnProperty("app.seed.enabled")
class DemoData implements ApplicationRunner {

    static final String HOST_EMAIL = "demo@posada.test";

    private final UserRepository users;
    private final PropertyRepository properties;
    private final PasswordEncoder passwords;

    DemoData(UserRepository users, PropertyRepository properties, PasswordEncoder passwords) {
        this.users = users;
        this.properties = properties;
        this.passwords = passwords;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        if (users.existsByEmail(HOST_EMAIL)) {
            return;
        }
        // Clave al azar: nadie puede ingresar con la cuenta de muestra.
        User host = users.save(new User(HOST_EMAIL, passwords.encode(UUID.randomUUID().toString()),
                "Anfitrión de muestra", Role.HOST));

        // Se cargan al revés: la búsqueda muestra primero lo más nuevo.
        add(host, "Refugio Sierra Clara", PropertyType.CABIN, "La Cumbrecita", "Córdoba", "sierras",
                "Cabaña de piedra y madera entre pinos, con arroyo a pocos pasos.",
                Set.of(Amenity.FIREPLACE, Amenity.KITCHEN, Amenity.PETS), room("Cabaña entera", 4, 66, 2));
        add(host, "Lodge Selva Misionera", PropertyType.INN, "Puerto Iguazú", "Misiones", "iguazu",
                "Habitaciones en medio de la selva, a minutos de las cataratas.",
                Set.of(Amenity.WIFI, Amenity.BREAKFAST, Amenity.POOL, Amenity.AIR_CONDITIONING),
                room("Doble en la selva", 2, 110, 5));
        add(host, "Apart Costa Norte", PropertyType.APARTMENT, "Mar del Plata", "Buenos Aires", "mardel",
                "Monoambiente luminoso a dos cuadras de la playa.",
                Set.of(Amenity.WIFI, Amenity.KITCHEN), room("Monoambiente", 2, 61, 4));
        add(host, "Hotel Colonial Alto", PropertyType.HOTEL, "Salta", "Salta", "salta",
                "Casona colonial restaurada a tres cuadras de la plaza principal.",
                Set.of(Amenity.WIFI, Amenity.BREAKFAST, Amenity.AIR_CONDITIONING),
                room("Doble", 2, 54, 8), room("Triple", 3, 72, 3));
        add(host, "Posada Las Viñas", PropertyType.INN, "Chacras de Coria", "Mendoza", "mendoza",
                "Posada entre viñedos, con pileta y desayuno en la galería.",
                Set.of(Amenity.WIFI, Amenity.BREAKFAST, Amenity.POOL, Amenity.PARKING),
                room("Doble", 2, 84, 4));
        add(host, "Hotel Puerto Moreno", PropertyType.HOTEL, "Bariloche", "Río Negro", "living",
                "Hotel sobre el lago, con spa y desayuno con vista a la cordillera.",
                Set.of(Amenity.WIFI, Amenity.BREAKFAST, Amenity.PARKING, Amenity.POOL),
                room("Doble", 2, 105, 6));
        add(host, "Apart Centro Cívico", PropertyType.APARTMENT, "Bariloche", "Río Negro", "dormitorio",
                "Departamento equipado a metros del Centro Cívico.",
                Set.of(Amenity.WIFI, Amenity.KITCHEN), room("Departamento", 3, 64, 3));
        add(host, "Cabañas del Cerro", PropertyType.CABIN, "Bariloche", "Río Negro", "sierras",
                "Cabañas enteras con hogar a leña, camino al cerro.",
                Set.of(Amenity.WIFI, Amenity.FIREPLACE, Amenity.KITCHEN, Amenity.PARKING),
                room("Cabaña entera", 4, 92, 3));
        add(host, "Hostería Arrayanes", PropertyType.INN, "Bariloche", "Río Negro", "bariloche",
                "Hostería de montaña a 200 metros del lago, con desayuno casero y vista a la cordillera.",
                Set.of(Amenity.WIFI, Amenity.BREAKFAST, Amenity.PARKING, Amenity.FIREPLACE),
                room("Doble estándar", 2, 78, 3), room("Suite vista al lago", 2, 112, 1),
                room("Cabaña familiar", 4, 145, 2));
    }

    private void add(User host, String name, PropertyType type, String city, String province, String picture,
            String description, Set<Amenity> amenities, RoomTypeRequest... rooms) {
        Property property = new Property(host);
        property.update(new PropertyRequest(name, type, description, city, province, "Calle de muestra 100",
                amenities));
        for (RoomTypeRequest request : rooms) {
            RoomType roomType = new RoomType(property);
            roomType.update(request);
            property.getRoomTypes().add(roomType);
        }
        List<String> pictures = List.of(picture, "dormitorio", "living");
        for (int i = 0; i < pictures.size(); i++) {
            String url = "/seed/" + pictures.get(i) + ".svg";
            property.getPhotos().add(new Photo(property, url, "seed:" + pictures.get(i), i + 1));
        }
        property.setPublished(true);
        properties.save(property);
    }

    private static RoomTypeRequest room(String name, int capacity, int price, int count) {
        return new RoomTypeRequest(name, capacity, BigDecimal.valueOf(price), count);
    }
}
