import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ETIQUETA_CATEGORIA } from '../../core/modelos/modelos';
import { EstadoReporte } from '../../core/servicios/estado-reporte';
import { Boton } from '../../shared/componentes/boton';
import { GraficoMensual } from '../../shared/componentes/grafico-mensual';
import { MedidorBarra, MedidorCircular, Tono } from '../../shared/componentes/medidores';
import { SelectorAnio } from '../../shared/componentes/selector-anio';
import { Tarjeta } from '../../shared/componentes/tarjeta';
import { CantidadPipe, CopPipe } from '../../shared/pipes/pipes';

@Component({
  selector: 'kv-dashboard',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, Tarjeta, Boton, MedidorCircular, MedidorBarra, GraficoMensual, SelectorAnio, CopPipe, CantidadPipe, DecimalPipe],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard {
  protected readonly estado = inject(EstadoReporte);
  protected readonly ETIQUETA_CATEGORIA = ETIQUETA_CATEGORIA;

  constructor() {
    if (!this.estado.reporte()) this.estado.cargar();
  }

  protected readonly r = this.estado.reporte;

  protected readonly margen = computed(() => {
    const r = this.r();
    if (!r) return 0;
    const base = Math.max(r.ingresosBrutosCop, Math.abs(r.gananciaNetaCop), 1);
    return Math.abs(r.gananciaNetaCop) / base;
  });

  protected readonly tonoResultado = computed<Tono>(() => {
    const neta = this.r()?.gananciaNetaCop ?? 0;
    return neta > 0 ? 'positivo' : neta < 0 ? 'negativo' : 'acento';
  });

  protected readonly confianza = computed(() => {
    const p = this.r()?.confianza ?? 0;
    const nivel = p >= 80 ? 'Alta' : p >= 50 ? 'Media' : 'Baja';
    const tono: Tono = p >= 80 ? 'positivo' : p >= 50 ? 'advertencia' : 'negativo';
    return { puntaje: p, nivel, tono };
  });

  protected readonly cifras = computed(() => {
    const r = this.r();
    if (!r) return [];
    return [
      { etiqueta: 'Total movido', valor: r.totalMovidoCop, nota: 'Compras, ventas y permutas del año' },
      { etiqueta: 'Ingresos brutos', valor: r.ingresosBrutosCop, nota: 'Ventas, permutas y recompensas' },
      {
        etiqueta: 'Impuesto estimado',
        valor: r.impuestoGananciaOcasionalEstimadoCop,
        nota: `Ganancia ocasional al ${Math.round(r.parametros.tarifaGananciaOcasional * 100)} %`,
      },
      { etiqueta: 'Patrimonio cripto', valor: r.patrimonioCriptoCostoFiscalCop, nota: 'Costo fiscal al 31 de diciembre' },
    ];
  });

  protected readonly posiciones = computed(() => (this.r()?.posicionesAlCierre ?? []).slice(0, 6));
}
