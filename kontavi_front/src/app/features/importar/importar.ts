import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Exchange, ResultadoImportacion } from '../../core/modelos/modelos';
import { EstadoReporte } from '../../core/servicios/estado-reporte';
import { ServicioImportaciones } from '../../core/servicios/importaciones';
import { ServicioNotificaciones } from '../../core/servicios/notificaciones';
import { Boton } from '../../shared/componentes/boton';
import { Opcion, Segmentado } from '../../shared/componentes/controles';
import { Tarjeta } from '../../shared/componentes/tarjeta';
import { BordeLiquido } from '../../shared/directivas/borde-liquido';
import { CopPipe } from '../../shared/pipes/pipes';

interface GuiaExchange {
  pasos: string[];
  columnas: string;
}

const TAMANO_MAXIMO = 20 * 1024 * 1024;

@Component({
  selector: 'kv-importar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, Tarjeta, Boton, Segmentado, BordeLiquido, CopPipe],
  templateUrl: './importar.html',
  styleUrl: './importar.scss',
})
export class Importar {
  private readonly api = inject(ServicioImportaciones);
  private readonly avisos = inject(ServicioNotificaciones);
  private readonly estadoReporte = inject(EstadoReporte);

  protected readonly opciones: Opcion<Exchange>[] = [
    { valor: 'binance', etiqueta: 'Binance' },
    { valor: 'bitso', etiqueta: 'Bitso' },
  ];
  protected readonly exchange = signal<Exchange>('binance');
  protected readonly archivo = signal<File | null>(null);
  protected readonly arrastrando = signal(false);
  protected readonly subiendo = signal(false);
  protected readonly resultado = signal<ResultadoImportacion | null>(null);

  protected readonly guias: Record<Exchange, GuiaExchange> = {
    binance: {
      pasos: ['Billetera → Historial de transacciones', 'Exportar historial de transacciones', 'Elige el rango (máx. 12 meses por archivo) y descarga el CSV'],
      columnas: 'User_ID, UTC_Time, Account, Operation, Coin, Change, Remark',
    },
    bitso: {
      pasos: ['Menú de perfil → Historial', 'Descarga «Operaciones» y, si quieres, «Fondeos y retiros»', 'Sube cada archivo por separado'],
      columnas: 'Operaciones: tid, created_at, book, side, major, minor, fees_amount, fees_currency · Fondeos/retiros: id, created_at, type, currency, amount',
    },
  };
  protected readonly guia = computed(() => this.guias[this.exchange()]);

  protected seleccionar(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    this.tomar(input.files?.[0] ?? null);
    input.value = '';
  }

  protected soltar(evento: DragEvent): void {
    evento.preventDefault();
    this.arrastrando.set(false);
    this.tomar(evento.dataTransfer?.files?.[0] ?? null);
  }

  protected arrastrar(evento: DragEvent, activo: boolean): void {
    evento.preventDefault();
    this.arrastrando.set(activo);
  }

  private tomar(archivo: File | null): void {
    if (!archivo) return;
    if (!/\.csv$/i.test(archivo.name)) {
      this.avisos.error('Formato no soportado', 'Sube el archivo .csv tal como lo exporta el exchange.');
      return;
    }
    if (archivo.size > TAMANO_MAXIMO) {
      this.avisos.error('Archivo demasiado grande', 'El máximo es 20 MB. Divide la exportación por rangos de fechas.');
      return;
    }
    this.resultado.set(null);
    this.archivo.set(archivo);
  }

  protected importar(): void {
    const archivo = this.archivo();
    if (!archivo || this.subiendo()) return;
    this.subiendo.set(true);
    this.api.importar(this.exchange(), archivo).subscribe({
      next: (r) => {
        this.subiendo.set(false);
        this.resultado.set(r);
        this.archivo.set(null);
        if (r.nuevas) this.estadoReporte.invalidar();
        this.avisos.exito('Importación terminada', `${r.nuevas} movimientos nuevos.`);
      },
      error: () => this.subiendo.set(false),
    });
  }

  protected tamano(bytes: number): string {
    return bytes < 1024 * 1024 ? `${Math.max(1, Math.round(bytes / 1024))} KB` : `${(bytes / 1024 / 1024).toFixed(1)} MB`;
  }
}
