package com.aquasample.usuarios.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Regla de clave en un solo lugar (registro, restablecer y cambio de clave):
 * de 8 a 64 caracteres, con al menos una letra y al menos un numero.
 * Cada regla que falle aparece como un mensaje separado.
 * El maximo de 64 es porque BCrypt solo considera los primeros 72 bytes.
 */
@NotBlank(message = "La clave es obligatoria")
@Size(min = 8, max = 64, message = "La clave debe tener entre 8 y 64 caracteres")
@Pattern(regexp = "(?s).*\\p{L}.*", message = "La clave debe tener al menos una letra")
@Pattern(regexp = "(?s).*\\d.*", message = "La clave debe tener al menos un numero")
@Constraint(validatedBy = {})
@Documented
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ClaveSegura {
    String message() default "La clave no cumple los requisitos";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
