package com.starbank.api.dto;
import java.util.List;
public class ResumenAdminRespuesta {
    public int totalClientes;
    public int clientesActivos;
    public int clientesInactivos;
    public int totalCuentas;
    public int cuentasActivas;
    public int cuentasBloqueadas;
    public int totalTransacciones;
    public List<RegistroActividadRespuesta> actividadReciente;
}
