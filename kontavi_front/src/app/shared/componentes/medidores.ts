import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export type Tono = 'acento' | 'positivo' | 'negativo' | 'advertencia';

let contador = 0;

@Component({
  selector: 'kv-medidor-circular',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { role: 'meter', '[attr.aria-valuenow]': 'porcentaje()', 'aria-valuemin': '0', 'aria-valuemax': '100', '[attr.aria-label]': 'etiqueta()' },
  template: `
    <svg viewBox="0 0 200 200" aria-hidden="true">
      <defs>
        <linearGradient [attr.id]="idGradiente" x1="0" y1="1" x2="1" y2="0">
          <stop offset="0" [attr.stop-color]="colorInicio()" />
          <stop offset="1" [attr.stop-color]="colorFin()" />
        </linearGradient>
      </defs>
      <circle class="pista-sombra" cx="100" cy="100" r="80" [attr.stroke-dasharray]="pista" />
      <circle class="pista" cx="100" cy="100" r="80" [attr.stroke-dasharray]="pista" />
      <circle
        class="arco"
        cx="100"
        cy="100"
        r="80"
        [attr.stroke]="'url(#' + idGradiente + ')'"
        [style.stroke-dasharray]="arco()"
        [style.--brillo]="colorFin()"
      />
    </svg>
    <div class="centro"><ng-content /></div>
  `,
  styles: `
    :host {
      position: relative;
      display: grid;
      place-items: center;
      width: var(--tamano, 210px);
      aspect-ratio: 1;
      max-width: 100%;
    }
    svg {
      position: absolute;
      inset: 0;
      width: 100%;
      height: 100%;
      transform: rotate(135deg);
      overflow: visible;
    }
    circle {
      fill: none;
      stroke-linecap: round;
    }
    .pista-sombra {
      stroke: rgba(0, 0, 0, 0.35);
      stroke-width: 18;
      transform: translateY(2px);
      transform-origin: center;
      filter: blur(3px);
    }
    .pista {
      stroke: rgba(255, 255, 255, 0.07);
      stroke-width: 16;
    }
    .arco {
      stroke-width: 12;
      filter: drop-shadow(0 0 8px color-mix(in oklab, var(--brillo) 70%, transparent));
      transition: stroke-dasharray 1.1s var(--curva-suave);
    }
    .centro {
      position: relative;
      text-align: center;
      display: grid;
      gap: 2px;
      padding: 0 22%;
    }
  `,
})
export class MedidorCircular {
  readonly valor = input.required<number>();
  readonly tono = input<Tono>('acento');
  readonly etiqueta = input<string>('');

  protected readonly idGradiente = `kv-medidor-${++contador}`;
  private readonly circunferencia = 2 * Math.PI * 80;
  private readonly recorrido = this.circunferencia * 0.75;
  protected readonly pista = `${this.recorrido} ${this.circunferencia}`;

  protected readonly porcentaje = computed(() => Math.round(Math.min(1, Math.max(0, this.valor())) * 100));
  protected readonly arco = computed(() => {
    const v = Math.min(1, Math.max(0, this.valor()));

    return `${Math.max(0.001, v * this.recorrido)} ${this.circunferencia}`;
  });
  protected readonly colorFin = computed(() => `var(--${this.tono() === 'acento' ? 'acento' : this.tono()})`);
  protected readonly colorInicio = computed(() =>
    this.tono() === 'acento' ? 'var(--acento-hondo)' : `color-mix(in oklab, var(--${this.tono()}) 55%, var(--acento))`,
  );
}

@Component({
  selector: 'kv-medidor-barra',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { role: 'meter', '[attr.aria-valuenow]': 'porcentaje()', 'aria-valuemin': '0', '[attr.aria-label]': 'etiqueta()' },
  template: `
    <div class="cabecera">
      <span class="nombre">{{ etiqueta() }}</span>
      <span class="estado" [class.supera]="supera()">
        {{ supera() ? '▲ Supera el tope' : porcentaje() + ' % del tope' }}
      </span>
    </div>
    <div class="pista">
      <div class="relleno" [class.supera]="supera()" [style.width.%]="ancho()"></div>
    </div>
    <div class="pie">
      <ng-content />
    </div>
  `,
  styles: `
    :host {
      display: grid;
      gap: 8px;
    }
    .cabecera,
    .pie {
      display: flex;
      justify-content: space-between;
      gap: 8px;
      font-size: 0.84rem;
    }
    .nombre {
      font-weight: 600;
    }
    .estado {
      color: var(--texto-3);
      font-variant-numeric: tabular-nums;
    }
    .estado.supera {
      color: var(--advertencia);
      font-weight: 600;
    }
    .pie {
      color: var(--texto-3);
      font-size: 0.78rem;
    }
    .pista {
      position: relative;
      height: 10px;
      border-radius: 999px;
      background: rgba(255, 255, 255, 0.06);
      box-shadow: inset 0 1px 2px rgba(0, 0, 0, 0.45), 0 1px 0 rgba(255, 255, 255, 0.05);
      overflow: hidden;
    }
    .relleno {
      height: 100%;
      border-radius: 999px;
      background: linear-gradient(90deg, var(--acento-hondo), var(--acento));
      box-shadow: 0 0 12px var(--acento-suave), inset 0 1px 0 rgba(255, 255, 255, 0.35);
      transition: width 1s var(--curva-suave);
    }
    .relleno.supera {
      background: linear-gradient(90deg, color-mix(in oklab, var(--advertencia) 60%, var(--acento)), var(--advertencia));
    }
  `,
})
export class MedidorBarra {
  readonly valor = input.required<number>();
  readonly tope = input.required<number>();
  readonly etiqueta = input('');

  protected readonly porcentaje = computed(() => (this.tope() > 0 ? Math.round((this.valor() / this.tope()) * 100) : 0));
  protected readonly supera = computed(() => this.valor() > this.tope());
  protected readonly ancho = computed(() => Math.min(100, Math.max(this.valor() > 0 ? 1.5 : 0, this.porcentaje())));
}
