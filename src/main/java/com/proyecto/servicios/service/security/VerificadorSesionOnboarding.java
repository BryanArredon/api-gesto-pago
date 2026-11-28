package com.proyecto.servicios.service.security;

import com.proyecto.servicios.client.OnboardingSesionClient;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Comprueba que la sesion de un token de {@code onboarding-clientes} siga vigente.
 *
 * <p>La administracion de sesiones es centralizada: onboarding es la unica fuente de verdad, de modo que
 * cerrar sesion en la web o iniciar sesion en el movil invalida el token tambien en este servicio. Las
 * respuestas positivas se recuerdan unos segundos por sesion para no consultar en cada peticion; esa es
 * la latencia maxima de una revocacion. Ante cualquier error se rechaza (fail closed).
 */
@Component
@Slf4j
public class VerificadorSesionOnboarding {

    private static final int MAX_ENTRADAS = 10_000;
    private static final String CODIGO_SESION_EXPIRADA = "sesion_expirada";

    private final OnboardingSesionClient cliente;
    private final long cacheMs;
    private final Map<String, Long> vigentesHasta = new ConcurrentHashMap<>();

    public VerificadorSesionOnboarding(
            OnboardingSesionClient cliente,
            @Value("${onboarding.sesion.cache:PT15S}") Duration cache) {
        this.cliente = cliente;
        this.cacheMs = cache.toMillis();
    }

    /** Resultado de la verificacion; los dos rechazos se informan al cliente con codigos distintos. */
    public enum Resultado {
        VIGENTE,
        /** Cerrada por logout, baja o porque se inicio sesion en otro canal. */
        REVOCADA,
        /** Vencida por inactividad o por duracion maxima. */
        EXPIRADA,
        /** onboarding-clientes no respondio: se rechaza (fail closed). */
        NO_VERIFICABLE
    }

    public boolean esVigente(String sesionId, String token) {
        return verificar(sesionId, token, false) == Resultado.VIGENTE;
    }

    /**
     * @param pasiva {@code true} para los sondeos automaticos de los clientes (contador de notificaciones,
     *     avisos del celular): se reenvia a onboarding para que no cuenten como actividad, o la sesion de un
     *     dispositivo desatendido nunca venceria por inactividad
     */
    public Resultado verificar(String sesionId, String token, boolean pasiva) {
        long ahora = System.currentTimeMillis();
        Long hasta = vigentesHasta.get(sesionId);
        if (hasta != null && hasta > ahora) {
            return Resultado.VIGENTE;
        }
        try {
            cliente.consultarSesion("Bearer " + token, pasiva ? "true" : null);
            if (vigentesHasta.size() > MAX_ENTRADAS) {
                vigentesHasta.entrySet().removeIf(e -> e.getValue() <= ahora);
            }
            vigentesHasta.put(sesionId, ahora + cacheMs);
            return Resultado.VIGENTE;
        } catch (FeignException.Unauthorized e) {
            vigentesHasta.remove(sesionId);
            String cuerpo = e.contentUTF8();
            return cuerpo != null && cuerpo.contains(CODIGO_SESION_EXPIRADA) ? Resultado.EXPIRADA : Resultado.REVOCADA;
        } catch (RuntimeException e) {
            log.warn("No fue posible verificar la sesion en onboarding-clientes: {}", e.getClass().getSimpleName());
            return Resultado.NO_VERIFICABLE;
        }
    }

    /** Olvida una sesion (por ejemplo, al recibir un 401 de onboarding en otra llamada). */
    public void olvidar(String sesionId) {
        vigentesHasta.remove(sesionId);
    }
}
