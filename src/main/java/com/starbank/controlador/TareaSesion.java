package com.starbank.controlador;

import com.starbank.excepciones.SesionExpiradaException;
import com.starbank.excepciones.SesionInvalidaException;
import com.starbank.modelo.entidades.Sesion;
import javax.swing.SwingWorker;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Function;

/** Ejecuta E/S fuera del EDT; solo entrega resultados a la sesión que inició la tarea. */
public final class TareaSesion {
    private TareaSesion() {}

    public static <T> void ejecutar(SesionControlador control, Function<Sesion, T> operacion,
                                   Consumer<T> completada, Consumer<Exception> error, Runnable terminada) {
        Sesion captura = control.getSesion();
        if (captura == null) { terminada.run(); return; }
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() { return operacion.apply(captura); }
            @Override protected void done() {
                if (!control.vigente(captura)) return;
                try {
                    T resultado = get();
                    terminada.run();
                    completada.accept(resultado);
                } catch (Exception e) {
                    terminada.run();
                    Throwable causa = e instanceof ExecutionException ? e.getCause() : e;
                    if (causa instanceof SesionInvalidaException || causa instanceof SesionExpiradaException)
                        control.notificarSesionInvalida((Exception) causa, captura);
                    else error.accept(causa instanceof Exception ex ? ex : new IllegalStateException("No se pudo completar la operación."));
                }
            }
        }.execute();
    }
}
