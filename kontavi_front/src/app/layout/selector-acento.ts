import { ChangeDetectionStrategy, Component, ElementRef, inject, signal } from '@angular/core';
import { ServicioTema } from '../core/servicios/tema';
import { BordeLiquido } from '../shared/directivas/borde-liquido';

@Component({
  selector: 'kv-selector-acento',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [BordeLiquido],
  host: { '(document:pointerdown)': 'cerrarSiFuera($event)', '(document:keydown.escape)': 'abierto.set(false)' },
  template: `
    <button
      type="button"
      kvLiquido
      class="disparador"
      [attr.aria-expanded]="abierto()"
      aria-label="Cambiar color de acento"
      (click)="abierto.set(!abierto())"
    >
      <span class="muestra" [style.background]="tema.acento()"></span>
    </button>
    @if (abierto()) {
      <div kvLiquido class="panel" role="dialog" aria-label="Color de acento">
        <span class="etiqueta">Acento</span>
        <div class="colores">
          @for (p of tema.predefinidos; track p.color) {
            <button
              type="button"
              class="color"
              [style.--c]="p.color"
              [class.activo]="p.color === tema.acento()"
              [attr.aria-label]="p.nombre"
              [attr.aria-pressed]="p.color === tema.acento()"
              [title]="p.nombre"
              (click)="tema.cambiar(p.color)"
            ></button>
          }
        </div>
        <label class="libre">
          <input type="color" [value]="tema.acento()" (input)="tema.cambiar($any($event.target).value)" />
          <span>Personalizado <code>{{ tema.acento() }}</code></span>
        </label>
      </div>
    }
  `,
  styles: `
    :host {
      position: relative;
    }
    .disparador {
      --liquido-altura: 4;
      --liquido-alcance: 18;
      display: grid;
      place-items: center;
      width: 42px;
      height: 42px;
      border: 0;
      border-radius: 50%;
      background: none;
      cursor: pointer;
    }
    .muestra {
      width: 18px;
      height: 18px;
      border-radius: 50%;
      box-shadow: 0 0 14px var(--acento), inset 0 1px 0 rgba(255, 255, 255, 0.6);
    }
    .panel {
      position: absolute;
      right: 0;
      top: calc(100% + 12px);
      z-index: 30;
      width: 232px;
      padding: 16px;
      border-radius: 22px;
      display: grid;
      gap: 12px;
      animation: aparecer 0.45s var(--curva-gota);
      transform-origin: top right;
    }
    .colores {
      display: grid;
      grid-template-columns: repeat(6, 1fr);
      gap: 8px;
    }
    .color {
      aspect-ratio: 1;
      border: 0;
      border-radius: 50%;
      background: var(--c);
      cursor: pointer;
      box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.5), 0 4px 10px -4px var(--c);
      transition: transform 0.35s var(--curva-gota);
    }
    .color:hover {
      transform: scale(1.12);
    }
    .color.activo {
      outline: 2px solid white;
      outline-offset: 2px;
    }
    .libre {
      display: flex;
      align-items: center;
      gap: 10px;
      font-size: 0.82rem;
      color: var(--texto-2);
      cursor: pointer;
    }
    .libre input {
      width: 28px;
      height: 28px;
      padding: 0;
      border: 0;
      border-radius: 8px;
      background: none;
      cursor: pointer;
    }
    code {
      font-family: var(--fuente-mono);
      color: var(--texto-3);
    }
    @keyframes aparecer {
      from {
        transform: scale(0.9) translateY(-6px);
      }
    }
  `,
})
export class SelectorAcento {
  protected readonly tema = inject(ServicioTema);
  protected readonly abierto = signal(false);
  private readonly elemento: HTMLElement = inject(ElementRef).nativeElement;

  protected cerrarSiFuera(evento: PointerEvent): void {
    if (this.abierto() && !this.elemento.contains(evento.target as Node)) this.abierto.set(false);
  }
}
