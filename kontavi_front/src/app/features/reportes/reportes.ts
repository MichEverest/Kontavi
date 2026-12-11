import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { CategoriaFiscal, ETIQUETA_CATEGORIA, ETIQUETA_METODO, FormatoExportacion, MetodoCosteo } from '../../core/modelos/modelos';
import { EstadoReporte } from '../../core/servicios/estado-reporte';
import { ServicioNotificaciones } from '../../core/servicios/notificaciones';
import { ServicioReportes } from '../../core/servicios/reportes';
import { Boton } from '../../shared/componentes/boton';
import { Opcion, Segmentado } from '../../shared/componentes/controles';
import { MedidorBarra } from '../../shared/componentes/medidores';
import { SelectorAnio } from '../../shared/componentes/selector-anio';
import { Tarjeta } from '../../shared/componentes/tarjeta';
import { CantidadPipe, CopPipe } from '../../shared/pipes/pipes';

type FiltroCategoria = 'TODAS' | CategoriaFiscal;

@Component({
  selector: 'kv-reportes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Tarjeta, Boton, Segmentado, MedidorBarra, SelectorAnio, CopPipe, CantidadPipe, DatePipe, DecimalPipe],
  templateUrl: './reportes.html',
  styleUrl: './reportes.scss',
})
export class Reportes {
  protected readonly estado = inject(EstadoReporte);
  private readonly api = inject(ServicioReportes);
  private readonly avisos = inject(ServicioNotificaciones);

  protected readonly r = this.estado.reporte;
  protected readonly ETIQUETA_CATEGORIA = ETIQUETA_CATEGORIA;
  protected readonly ETIQUETA_METODO = ETIQUETA_METODO;

  protected readonly opcionesMetodo: Opcion<MetodoCosteo>[] = [
    { valor: 'PROMEDIO_PONDERADO', etiqueta: 'Promedio ponderado' },
    { valor: 'FIFO', etiqueta: 'FIFO' },
  ];
  protected readonly opcionesFiltro: Opcion<FiltroCategoria>[] = [
    { valor: 'TODAS', etiqueta: 'Todas' },
    { valor: 'GANANCIA_OCASIONAL', etiqueta: 'Ganancia ocasional' },
    { valor: 'RENTA_LIQUIDA_CEDULA_GENERAL', etiqueta: 'Renta líquida' },
  ];

  protected readonly filtro = signal<FiltroCategoria>('TODAS');
  protected readonly exportando = signal<FormatoExportacion | null>(null);
  protected readonly limite = signal(50);

  protected readonly operaciones = computed(() => {
    const ops = this.r()?.operaciones ?? [];
    const f = this.filtro();
    return f === 'TODAS' ? ops : ops.filter((o) => o.categoria === f);
  });
  protected readonly visibles = computed(() => this.operaciones().slice(0, this.limite()));
  protected readonly sinCosto = computed(() => (this.r()?.operaciones ?? []).filter((o) => !o.costoConocido).length);

  constructor() {
    if (!this.estado.reporte()) this.estado.cargar();
  }

  protected cambiarMetodo(metodo: MetodoCosteo): void {
    if (metodo !== this.estado.metodo()) this.estado.cambiarMetodo(metodo);
  }

  protected exportar(formato: FormatoExportacion): void {
    if (this.exportando()) return;
    this.exportando.set(formato);
    const anio = this.estado.anio();
    this.api.exportar(anio, this.estado.metodo(), formato).subscribe({
      next: (blob) => {
        const url = URL.createObjectURL(blob);
        const enlace = document.createElement('a');
        enlace.href = url;
        enlace.download = `kontavi-reporte-${anio}.${formato === 'PDF' ? 'pdf' : 'xlsx'}`;
        enlace.click();
        setTimeout(() => URL.revokeObjectURL(url), 2000);
        this.exportando.set(null);
        this.avisos.exito('Reporte descargado', enlace.download);
      },
      error: () => this.exportando.set(null),
    });
  }
}
