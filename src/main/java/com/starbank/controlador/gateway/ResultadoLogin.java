package com.starbank.controlador.gateway;

import com.starbank.modelo.entidades.Sesion;
import com.starbank.modelo.entidades.Usuario;

public record ResultadoLogin(Sesion sesion, Usuario usuario) {}
