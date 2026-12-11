import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { BordeLiquido } from '../directivas/borde-liquido';

@Component({
  selector: 'kv-tarjeta',
  changeDetection: ChangeDetectionStrategy.OnPush,
  hostDirectives: [
    {
      directive: BordeLiquido,
      inputs: ['kvLiquidoRadio: radio', 'kvLiquidoAltura: altura', 'kvLiquidoEstatico: estatico'],
    },
  ],
  host: {
    '[class.interactiva]': 'interactiva()',
    '[class.compacta]': 'compacta()',
  },
  template: `
    @if (titulo() || subtitulo()) {
      <header class="cabecera">
        <div>
          @if (titulo()) {
            <h3>{{ titulo() }}</h3>
          }
          @if (subtitulo()) {
            <p>{{ subtitulo() }}</p>
          }
        </div>
        <ng-content select="[accion]" />
      </header>
    }
    <ng-content />
  `,
  styles: `
    :host {
      display: block;
      padding: clamp(18px, 2.4vw, 28px);
      border-radius: var(--radio-xl);
      transition: transform 0.5s var(--curva-suave);
    }
    :host(.compacta) {
      padding: clamp(14px, 1.8vw, 20px);
    }
    :host(.interactiva) {
      cursor: pointer;
    }
    :host(.interactiva:hover) {
      transform: translateY(-3px);
    }
    .cabecera {
      display: flex;
      align-items: flex-start;
      justify-content: space-between;
      gap: 12px;
      margin-bottom: 18px;
    }
    h3 {
      font-size: 1.02rem;
      font-weight: 620;
    }
    p {
      color: var(--texto-3);
      font-size: 0.85rem;
      margin-top: 3px;
    }
  `,
})
export class Tarjeta {
  readonly titulo = input<string>();
  readonly subtitulo = input<string>();
  readonly interactiva = input(false);
  readonly compacta = input(false);
}
