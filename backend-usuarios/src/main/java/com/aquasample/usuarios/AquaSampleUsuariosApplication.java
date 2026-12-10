package com.aquasample.usuarios;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Microservicio de usuarios de AquaSample: cuentas, roles, login y recuperacion de clave. */
@SpringBootApplication
public class AquaSampleUsuariosApplication {

    public static void main(String[] args) {
        SpringApplication.run(AquaSampleUsuariosApplication.class, args);
    }
}
