import { Injectable, computed, inject, signal } from '@angular/core';
import { ErrorApi, MetodoCosteo, Reporte } from '../modelos/modelos';
import { ServicioReportes } from './reportes';

@Injectable({ providedIn: 'root' })
export class EstadoReporte {
  private readonly api = inject(ServicioReportes);

  readonly anioActual = new Date().getFullYear();
  readonly aniosDisponibles = Array.from({ length: 6 }, (_, i) => this.anioActual - i);

  readonly anio = signal(this.anioActual);
  readonly metodo = signal<MetodoCosteo>('PROMEDIO_PONDERADO');
  readonly reporte = signal<Reporte | null>(null);
  readonly cargando = signal(false);
  readonly error = signal<string | null>(null);

  readonly hayDatos = computed(() => {
    const r = this.reporte();
    return !!r && (r.operaciones.length > 0 || r.totalMovidoCop > 0 || r.posicionesAlCierre.length > 0);
  });

  private solicitud = 0;

  cambiarAnio(anio: number): void {
    this.anio.set(anio);
    this.cargar();
  }

  cambiarMetodo(metodo: MetodoCosteo): void {
    this.metodo.set(metodo);
    this.cargar();
  }

  cargar(): void {
    const id = ++this.solicitud;
    this.cargando.set(true);
    this.error.set(null);
    this.api.obtener(this.anio(), this.metodo()).subscribe({
      next: (r) => {
        if (id !== this.solicitud) return;
        this.reporte.set(r);
        this.cargando.set(false);
      },
      error: (e: ErrorApi) => {
        if (id !== this.solicitud) return;
        this.error.set(e.detalle);
        this.cargando.set(false);
      },
    });
  }

  invalidar(): void {
    this.reporte.set(null);
  }
}
