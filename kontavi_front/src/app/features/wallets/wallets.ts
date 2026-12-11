import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Wallet } from '../../core/modelos/modelos';
import { EstadoReporte } from '../../core/servicios/estado-reporte';
import { ServicioNotificaciones } from '../../core/servicios/notificaciones';
import { ServicioWallets } from '../../core/servicios/wallets';
import { Boton } from '../../shared/componentes/boton';
import { Campo } from '../../shared/componentes/controles';
import { Tarjeta } from '../../shared/componentes/tarjeta';
import { CopPipe, DireccionCortaPipe, HaceCuantoPipe } from '../../shared/pipes/pipes';

const DIRECCION_SOLANA = /^[1-9A-HJ-NP-Za-km-z]{32,44}$/;

@Component({
  selector: 'kv-wallets',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, Tarjeta, Boton, Campo, DireccionCortaPipe, HaceCuantoPipe],
  templateUrl: './wallets.html',
  styleUrl: './wallets.scss',
})
export class Wallets {
  private readonly api = inject(ServicioWallets);
  private readonly avisos = inject(ServicioNotificaciones);
  private readonly estadoReporte = inject(EstadoReporte);

  protected readonly wallets = signal<Wallet[]>([]);
  protected readonly cargandoLista = signal(true);
  protected readonly direccion = signal('');
  protected readonly alias = signal('');
  protected readonly registrando = signal(false);
  protected readonly sincronizando = signal<ReadonlySet<string>>(new Set());
  protected readonly confirmarEliminar = signal<string | null>(null);
  protected readonly copiada = signal<string | null>(null);

  protected readonly errorDireccion = computed(() => {
    const d = this.direccion().trim();
    if (!d) return null;
    return DIRECCION_SOLANA.test(d) ? null : 'No parece una dirección pública de Solana (base58, 32 a 44 caracteres).';
  });
  protected readonly puedeRegistrar = computed(() => !!this.direccion().trim() && !this.errorDireccion() && !this.registrando());

  constructor() {
    this.recargar();
  }

  private recargar(): void {
    this.api.listar().subscribe({
      next: (w) => {
        this.wallets.set(w);
        this.cargandoLista.set(false);
      },
      error: () => this.cargandoLista.set(false),
    });
  }

  protected registrar(evento: Event): void {
    evento.preventDefault();
    if (!this.puedeRegistrar()) return;
    this.registrando.set(true);
    this.api.registrar({ direccion: this.direccion().trim(), alias: this.alias().trim() || null }).subscribe({
      next: (wallet) => {
        this.wallets.update((l) => [...l, wallet]);
        this.direccion.set('');
        this.alias.set('');
        this.registrando.set(false);
        this.avisos.exito('Wallet conectada', 'Importando su historial…');
        this.sincronizar(wallet);
      },
      error: () => this.registrando.set(false),
    });
  }

  protected sincronizar(wallet: Wallet): void {
    this.marcar(wallet.id, true);
    this.api.sincronizar(wallet.id).subscribe({
      next: (r) => {
        this.marcar(wallet.id, false);
        const resumen = r.resumenAnioActual;
        this.avisos.exito(
          r.nuevas ? `${r.nuevas} movimientos nuevos` : 'Todo al día',
          resumen
            ? `Resultado ${resumen.anio}: ${new CopPipe().transform(resumen.gananciaNetaCop, 'signo')} · confianza ${resumen.confianza}/100`
            : r.errorRecalculo ?? `${r.leidas} transacciones revisadas, sin cambios.`,
        );
        if (r.nuevas) this.estadoReporte.invalidar();
        this.recargar();
      },
      error: () => this.marcar(wallet.id, false),
    });
  }

  protected eliminar(wallet: Wallet): void {
    if (this.confirmarEliminar() !== wallet.id) {
      this.confirmarEliminar.set(wallet.id);
      setTimeout(() => this.confirmarEliminar.update((id) => (id === wallet.id ? null : id)), 4000);
      return;
    }
    this.api.eliminar(wallet.id).subscribe(() => {
      this.wallets.update((l) => l.filter((w) => w.id !== wallet.id));
      this.estadoReporte.invalidar();
      this.avisos.exito('Wallet eliminada', 'Sus transacciones ya no cuentan en el reporte.');
    });
  }

  protected async copiar(direccion: string): Promise<void> {
    try {
      await navigator.clipboard.writeText(direccion);
      this.copiada.set(direccion);
      setTimeout(() => this.copiada.set(null), 1600);
    } catch {
    }
  }

  private marcar(id: string, activo: boolean): void {
    this.sincronizando.update((s) => {
      const nuevo = new Set(s);
      if (activo) nuevo.add(id);
      else nuevo.delete(id);
      return nuevo;
    });
  }
}
