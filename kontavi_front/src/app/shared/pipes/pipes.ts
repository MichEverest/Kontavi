import { Pipe, PipeTransform } from '@angular/core';

const COP = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 });
const COP_COMPACTO = new Intl.NumberFormat('es-CO', {
  style: 'currency',
  currency: 'COP',
  notation: 'compact',
  maximumFractionDigits: 1,
});
const CANTIDAD = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 8 });

@Pipe({ name: 'cop' })
export class CopPipe implements PipeTransform {
  transform(valor: number | null | undefined, modo: 'completo' | 'compacto' | 'signo' | 'signo-compacto' = 'completo'): string {
    if (valor == null || Number.isNaN(valor)) return '—';
    const compacto = modo === 'compacto' || modo === 'signo-compacto';
    const formato = compacto ? COP_COMPACTO : COP;
    const texto = formato.format(Math.abs(valor)).replace(/ /g, ' ');
    const conSigno = modo === 'signo' || modo === 'signo-compacto';
    if (valor < 0) return `−${texto}`;
    return conSigno && valor > 0 ? `+${texto}` : texto;
  }
}

@Pipe({ name: 'cantidad' })
export class CantidadPipe implements PipeTransform {
  transform(valor: number | null | undefined): string {
    return valor == null ? '—' : CANTIDAD.format(valor);
  }
}

@Pipe({ name: 'direccionCorta' })
export class DireccionCortaPipe implements PipeTransform {
  transform(direccion: string | null | undefined, extremos = 4): string {
    if (!direccion) return '';
    return direccion.length <= extremos * 2 + 1 ? direccion : `${direccion.slice(0, extremos)}…${direccion.slice(-extremos)}`;
  }
}

@Pipe({ name: 'haceCuanto' })
export class HaceCuantoPipe implements PipeTransform {
  private readonly rtf = new Intl.RelativeTimeFormat('es', { numeric: 'auto' });

  transform(fecha: string | null | undefined): string {
    if (!fecha) return 'nunca';
    const segundos = (new Date(fecha).getTime() - Date.now()) / 1000;
    const unidades: [Intl.RelativeTimeFormatUnit, number][] = [
      ['year', 31536000],
      ['month', 2592000],
      ['day', 86400],
      ['hour', 3600],
      ['minute', 60],
    ];
    for (const [unidad, s] of unidades) {
      if (Math.abs(segundos) >= s) return this.rtf.format(Math.round(segundos / s), unidad);
    }
    return 'justo ahora';
  }
}
