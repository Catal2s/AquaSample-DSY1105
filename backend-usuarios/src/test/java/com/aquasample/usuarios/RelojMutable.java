package com.aquasample.usuarios;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/** Reloj de pruebas: se puede adelantar para simular que vence un token o un codigo. */
public class RelojMutable extends Clock {

    private Instant ahora;
    private final ZoneId zona;

    public RelojMutable(Instant inicio) {
        this(inicio, ZoneId.of("America/Santiago"));
    }

    private RelojMutable(Instant inicio, ZoneId zona) {
        this.ahora = inicio;
        this.zona = zona;
    }

    public void adelantar(Duration tiempo) {
        ahora = ahora.plus(tiempo);
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new RelojMutable(ahora, zone);
    }

    @Override
    public Instant instant() {
        return ahora;
    }
}
