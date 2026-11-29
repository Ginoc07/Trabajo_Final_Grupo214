package com.grupo214.inventario;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableAsync
@EnableScheduling
public class InventarioApplication {

    public static void main(String[] args) {
        // Las fechas sin hora (LocalDate) se guardan como medianoche UTC en cualquier entorno,
        // evitando corrimientos de un día entre la máquina local y el servidor.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(InventarioApplication.class, args);
    }
}
