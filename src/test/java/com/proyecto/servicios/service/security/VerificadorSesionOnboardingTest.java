package com.proyecto.servicios.service.security;

import com.proyecto.servicios.client.OnboardingSesionClient;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerificadorSesionOnboardingTest {

    private final OnboardingSesionClient cliente = mock(OnboardingSesionClient.class);
    private final VerificadorSesionOnboarding verificador = new VerificadorSesionOnboarding(cliente, Duration.ofSeconds(15));

    @Test
    void sesionVigenteSeRecuerdaDuranteLaCache() {
        when(cliente.consultarSesion(anyString(), isNull())).thenReturn(Map.of());

        assertEquals(VerificadorSesionOnboarding.Resultado.VIGENTE, verificador.verificar("s1", "t", false));
        assertEquals(VerificadorSesionOnboarding.Resultado.VIGENTE, verificador.verificar("s1", "t", false));
        verify(cliente, times(1)).consultarSesion("Bearer t", null);
    }

    @Test
    void distingueSesionRevocadaDeExpirada() {
        when(cliente.consultarSesion("Bearer revocada", null)).thenThrow(noAutorizado("{\"codigo\":\"sesion_revocada\"}"));
        when(cliente.consultarSesion("Bearer expirada", null)).thenThrow(noAutorizado("{\"codigo\":\"sesion_expirada\"}"));

        assertEquals(VerificadorSesionOnboarding.Resultado.REVOCADA, verificador.verificar("s1", "revocada", false));
        assertEquals(VerificadorSesionOnboarding.Resultado.EXPIRADA, verificador.verificar("s2", "expirada", false));
    }

    @Test
    void laConsultaPasivaSeReenviaAOnboarding() {
        when(cliente.consultarSesion("Bearer t", "true")).thenReturn(Map.of());

        assertEquals(VerificadorSesionOnboarding.Resultado.VIGENTE, verificador.verificar("s1", "t", true));
        verify(cliente).consultarSesion("Bearer t", "true");
    }

    @Test
    void sinRespuestaDeOnboardingSeRechaza() {
        when(cliente.consultarSesion(anyString(), isNull())).thenThrow(new RuntimeException("timeout"));

        assertEquals(VerificadorSesionOnboarding.Resultado.NO_VERIFICABLE, verificador.verificar("s1", "t", false));
    }

    private static FeignException.Unauthorized noAutorizado(String cuerpo) {
        Request request = Request.create(Request.HttpMethod.POST, "/auth/sesion", Map.of(), null,
                StandardCharsets.UTF_8, null);
        return new FeignException.Unauthorized("401", request, cuerpo.getBytes(StandardCharsets.UTF_8), Map.of());
    }
}
