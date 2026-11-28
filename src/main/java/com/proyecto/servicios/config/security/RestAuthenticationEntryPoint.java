package com.proyecto.servicios.config.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.exception.ApiException;
import com.proyecto.servicios.model.ErrorResponse;
import com.proyecto.servicios.service.security.VerificadorSesionOnboarding;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        ApiException api = excepcionPara(request.getAttribute(JwtAuthenticationFilter.ATRIBUTO_MOTIVO_RECHAZO));
        response.setStatus(api.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(),
                new ErrorResponse(api.getCode(), api.getMessage(), MDC.get(TraceIdFilter.TRACE_ID)));
    }

    /**
     * Mismos codigos que {@code onboarding-clientes} para que web y movil expliquen por que se cerro la
     * sesion (p. ej. "se inicio sesion en otro dispositivo") sin importar que servicio la rechazo.
     */
    private static ApiException excepcionPara(Object motivo) {
        if (motivo == VerificadorSesionOnboarding.Resultado.REVOCADA) {
            return ApiException.sesionRevocada();
        }
        if (motivo == VerificadorSesionOnboarding.Resultado.EXPIRADA) {
            return ApiException.sesionExpirada();
        }
        return ApiException.noAutenticado();
    }
}