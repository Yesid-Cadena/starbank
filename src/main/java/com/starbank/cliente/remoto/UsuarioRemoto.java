package com.starbank.cliente.remoto;

import com.starbank.modelo.entidades.ClaveProtegida;
import com.starbank.modelo.entidades.Usuario;
import com.starbank.modelo.enumeraciones.EstadoUsuario;
import com.starbank.modelo.enumeraciones.Rol;
import java.time.LocalDateTime;

public final class UsuarioRemoto extends Usuario {
    private final Rol rol;

    public UsuarioRemoto(String identificacion, String nombre, String correo, String telefono,
                         Rol rol, EstadoUsuario estado) {
        super(identificacion, nombre, correo, telefono, claveMarcador(), LocalDateTime.now(), estado);
        this.rol = rol;
    }

    private UsuarioRemoto(UsuarioRemoto original) {
        super(original);
        this.rol = original.rol;
    }

    private static ClaveProtegida claveMarcador() {
        return ClaveProtegida.reconstruir(new byte[16], new byte[32], 1);
    }

    @Override public Usuario copiar() { return new UsuarioRemoto(this); }
    @Override public Rol obtenerRol() { return rol; }
}
