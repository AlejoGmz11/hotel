package ar.posada.listing;

import static org.assertj.core.api.Assertions.assertThat;

import ar.posada.TestcontainersConfig;
import ar.posada.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest
@Import(TestcontainersConfig.class)
class DemoDataTests {

    @Autowired
    UserRepository users;

    @Autowired
    PropertyRepository properties;

    @Autowired
    PasswordEncoder passwords;

    @Test
    void cargaLosAlojamientosDeMuestraUnaSolaVez() {
        DemoData demo = new DemoData(users, properties, passwords);
        demo.run(null);
        demo.run(null);

        LocalDate sinFecha = LocalDate.of(1900, 1, 1);
        var bariloche = properties.search("%bariloche%", EnumSet.allOf(PropertyType.class), 1, BigDecimal.ZERO,
                BigDecimal.valueOf(1000), EnumSet.allOf(Amenity.class), 0, sinFecha, sinFecha,
                PageRequest.of(0, 20));
        assertThat(bariloche.getTotalElements()).isEqualTo(4);
    }
}
