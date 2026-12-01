package com.starbank.api.dto;
public class ErrorRespuesta {
    public String codigo;
    public String mensaje;
    public ErrorRespuesta() {}
    public ErrorRespuesta(String codigo, String mensaje) { this.codigo = codigo; this.mensaje = mensaje; }
}
