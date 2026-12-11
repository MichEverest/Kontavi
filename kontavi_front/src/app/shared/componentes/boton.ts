import { ChangeDetectionStrategy, Component, ElementRef, inject, input } from '@angular/core';
import { BordeLiquido } from '../directivas/borde-liquido';

@Component({
  selector: 'button[kvBoton], a[kvBoton]',
  changeDetection: ChangeDetectionStrategy.OnPush,
  hostDirectives: [{ directive: BordeLiquido, inputs: ['kvLiquidoEstatico: estatico'] }],
  host: {
    class: 'gota',
    '[class.gota--primario]': "variante() === 'primario'",
    '[class.gota--secundario]': "variante() === 'secundario'",
    '[class.gota--fantasma]': "variante() === 'fantasma'",
    '[class.gota--peligro]': "variante() === 'peligro'",
    '[class.pequeno]': 'pequeno()',
    '[attr.aria-busy]': 'cargando() || null',
    '(click)': 'punch()',
  },
  template: `
    @if (cargando()) {
      <span class="giro" aria-hidden="true"></span>
    }
    <ng-content />
  `,
  styles: `
    :host {
      --liquido-altura: 5;
      --liquido-alcance: 24;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      min-height: 44px;
      padding: 0 22px;
      border: 0;
      border-radius: 999px;
      background: transparent;
      color: var(--texto);
      font-weight: 600;
      font-size: 0.92rem;
      letter-spacing: 0.005em;
      white-space: nowrap;
      cursor: pointer;
      user-select: none;
      -webkit-tap-highlight-color: transparent;
      transition: color 0.2s;
    }
    :host(.pequeno) {
      min-height: 36px;
      padding: 0 16px;
      font-size: 0.84rem;
    }
    :host(.gota--primario) {
      --vidrio-relleno: color-mix(in oklab, var(--acento) 62%, rgba(10, 14, 28, 0.35));
      --vidrio-relleno-alto: rgba(255, 255, 255, 0.28);
      --vidrio-relleno-bajo: rgba(255, 255, 255, 0.02);
      --sombra-vidrio: 0 14px 30px -12px color-mix(in oklab, var(--acento) 75%, transparent), 0 4px 10px -4px rgba(0, 0, 0, 0.5);
      color: white;
      text-shadow: 0 1px 2px rgba(0, 0, 0, 0.25);
    }
    :host(.gota--secundario) {
      --sombra-vidrio: 0 10px 24px -14px rgba(0, 0, 0, 0.7);
    }
    :host(.gota--peligro) {
      --vidrio-relleno: color-mix(in oklab, var(--negativo) 22%, rgba(10, 14, 28, 0.4));
      --sombra-vidrio: none;
      color: color-mix(in oklab, var(--negativo) 80%, white);
    }
    :host(.gota--fantasma) {
      --vidrio-relleno: transparent;
      --vidrio-relleno-alto: transparent;
      --vidrio-relleno-bajo: transparent;
      --sombra-vidrio: none;
      color: var(--texto-2);
    }
    :host(.gota--fantasma:hover) {
      color: var(--texto);
    }
    :host([disabled]) {
      opacity: 0.5;
      cursor: not-allowed;
      pointer-events: none;
    }
    .giro {
      width: 15px;
      height: 15px;
      border-radius: 50%;
      border: 2px solid currentColor;
      border-right-color: transparent;
      animation: girar 0.8s linear infinite;
    }
    @keyframes girar {
      to {
        transform: rotate(1turn);
      }
    }
  `,
})
export class Boton {
  readonly variante = input<'primario' | 'secundario' | 'fantasma' | 'peligro'>('secundario');
  readonly cargando = input(false);
  readonly pequeno = input(false);

  private readonly elemento: HTMLElement = inject(ElementRef).nativeElement;

  punch(): void {
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    this.elemento.animate(
      [
        { transform: 'scale(1)' },
        { transform: 'scale(0.88, 0.9)', offset: 0.22 },
        { transform: 'scale(1.06, 1.04)', offset: 0.5 },
        { transform: 'scale(0.98)', offset: 0.75 },
        { transform: 'scale(1)' },
      ],
      { duration: 460, easing: 'cubic-bezier(0.3, 0.7, 0.4, 1)' },
    );
  }
}
