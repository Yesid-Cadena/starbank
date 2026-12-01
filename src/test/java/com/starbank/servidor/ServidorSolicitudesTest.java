package com.starbank.servidor;

import com.starbank.api.json.JsonUtil;
import com.starbank.cliente.remoto.GatewaySolicitudRemoto;
import com.starbank.controlador.gateway.GatewaySolicitudLocal;
import com.starbank.excepciones.*;
import com.starbank.modelo.enumeraciones.EstadoSolicitud;
import com.starbank.soporte.BancoPrueba;
import org.junit.jupiter.api.Test;
import java.net.URI;
import java.net.http.*;
import static org.junit.jupiter.api.Assertions.*;

class ServidorSolicitudesTest extends BancoPrueba {
    @Test void contratoRemotoLocalPropiedadYErroresHttp() throws Exception {
        var servidor = new StarBankServidor(configuracion, 0);
        servidor.iniciar();
        try (var http = HttpClient.newHttpClient()) {
            String base = "http://127.0.0.1:" + servidor.obtenerPuerto();
            var remoto = new GatewaySolicitudRemoto(base, http);
            var local = new GatewaySolicitudLocal(configuracion);
            String ana = iniciarSesionId("ana@example.com"), luis = iniciarSesionId("luis@example.com");
            String admin = sesionAdmin.obtenerIdentificador();
            var s = remoto.crear(ana, "Consulta", "Texto privado");
            assertEquals(local.propia(ana, s.identificador()), s);
            assertEquals(1, remoto.propias(ana).size());
            assertEquals(1, remoto.listar(admin).size());
            assertThrows(AccesoDenegadoException.class, () -> remoto.propia(luis, s.identificador()));
            assertThrows(AccesoDenegadoException.class, () -> remoto.listar(ana));
            remoto.cambiarEstado(admin, s.identificador(), EstadoSolicitud.EN_ATENCION, 0);
            remoto.responder(admin, s.identificador(), "Respuesta administrativa", 1);
            remoto.cambiarEstado(admin, s.identificador(), EstadoSolicitud.RESUELTA, 2);
            var detalle = remoto.propia(ana, s.identificador());
            assertEquals("RESUELTA", detalle.estado());
            assertEquals(4, detalle.historial().size());
            assertEquals(detalle, local.consultar(admin, s.identificador()));
            String json = JsonUtil.aJson(detalle);
            for (String secreto : new String[]{"clave", "sal", "tokenSesion", "jdbc:"}) assertFalse(json.contains("\"" + secreto + "\""));
            assertThrows(RegistroDuplicadoException.class, () -> remoto.responder(admin, s.identificador(), "Respuesta vieja", 1));
            assertThrows(ValidacionException.class, () -> remoto.crear(ana, " ", " "));
            assertThrows(SesionInvalidaException.class, () -> remoto.propias("invalida"));
            var mal = http.send(HttpRequest.newBuilder(URI.create(base + "/api/solicitudes"))
                    .header("Authorization", "Bearer " + ana).POST(HttpRequest.BodyPublishers.ofString("{")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(400, mal.statusCode());
            var eliminar = http.send(HttpRequest.newBuilder(URI.create(base + "/api/solicitudes/" + s.identificador()))
                    .header("Authorization", "Bearer " + ana).DELETE().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(405, eliminar.statusCode());
        } finally { servidor.detener(); }
    }
}
