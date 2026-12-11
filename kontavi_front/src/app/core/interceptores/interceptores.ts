import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { ErrorApi } from '../modelos/modelos';
import { ServicioNotificaciones } from '../servicios/notificaciones';

const CLAVE_USUARIO = 'kontavi.usuario';

function usuarioLocal(): string {
  try {
    let id = localStorage.getItem(CLAVE_USUARIO);
    if (!id) {
      id = crypto.randomUUID();
      localStorage.setItem(CLAVE_USUARIO, id);
    }
    return id;
  } catch {
    return 'local';
  }
}

export const interceptorUsuario: HttpInterceptorFn = (req, next) =>
  next(req.clone({ setHeaders: { 'X-Usuario-Id': usuarioLocal() } }));

export const interceptorErrores: HttpInterceptorFn = (req, next) => {
  const notificaciones = inject(ServicioNotificaciones);

  return next(req).pipe(
    catchError((respuesta: unknown) => {
      if (!(respuesta instanceof HttpErrorResponse)) return throwError(() => respuesta);
      return from(normalizar(respuesta)).pipe(
        switchMap((error) => {
          notificaciones.error(error.titulo, error.detalle);
          return throwError(() => error);
        }),
      );
    }),
  );
};

async function normalizar(respuesta: HttpErrorResponse): Promise<ErrorApi> {
  if (respuesta.status === 0) {
    return { estado: 0, titulo: 'Sin conexión', detalle: 'No se pudo contactar el servidor de Kontavi. ¿Está corriendo el backend?' };
  }
  let cuerpo: unknown = respuesta.error;
  if (cuerpo instanceof Blob) {
    try {
      cuerpo = JSON.parse(await cuerpo.text());
    } catch {
      cuerpo = null;
    }
  }
  const problema = (cuerpo ?? {}) as { title?: string; detail?: string };
  return {
    estado: respuesta.status,
    titulo: problema.title ?? `Error ${respuesta.status}`,
    detalle: problema.detail ?? respuesta.message,
  };
}
