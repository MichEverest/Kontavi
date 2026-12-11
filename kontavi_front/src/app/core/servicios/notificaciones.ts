import { Injectable, signal } from '@angular/core';

export type TipoNotificacion = 'exito' | 'error' | 'info';

export interface Notificacion {
  id: number;
  tipo: TipoNotificacion;
  titulo: string;
  detalle?: string;
}

@Injectable({ providedIn: 'root' })
export class ServicioNotificaciones {
  private contador = 0;
  readonly lista = signal<Notificacion[]>([]);

  mostrar(tipo: TipoNotificacion, titulo: string, detalle?: string, duracionMs = 5200): void {
    const id = ++this.contador;
    this.lista.update((l) => [...l.slice(-3), { id, tipo, titulo, detalle }]);
    setTimeout(() => this.cerrar(id), duracionMs);
  }

  exito(titulo: string, detalle?: string): void {
    this.mostrar('exito', titulo, detalle);
  }

  error(titulo: string, detalle?: string): void {
    this.mostrar('error', titulo, detalle, 8000);
  }

  cerrar(id: number): void {
    this.lista.update((l) => l.filter((n) => n.id !== id));
  }
}
