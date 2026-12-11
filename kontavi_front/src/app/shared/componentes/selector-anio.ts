import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { EstadoReporte } from '../../core/servicios/estado-reporte';
import { BordeLiquido } from '../directivas/borde-liquido';

@Component({
  selector: 'kv-selector-anio',
  changeDetection: ChangeDetectionStrategy.OnPush,
  hostDirectives: [BordeLiquido],
  template: `
    <label class="sr-only" for="kv-anio">Año gravable</label>
    <select id="kv-anio" [value]="estado.anio()" (change)="estado.cambiarAnio(+$any($event.target).value)">
      @for (a of estado.aniosDisponibles; track a) {
        <option [value]="a" [selected]="a === estado.anio()">{{ a }}</option>
      }
    </select>
    <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m6 9 6 6 6-6" /></svg>
  `,
  styles: `
    :host {
      --liquido-altura: 5;
      --liquido-alcance: 22;
      position: relative;
      display: inline-flex;
      align-items: center;
      border-radius: 999px;
      min-height: 44px;
    }
    select {
      appearance: none;
      border: 0;
      background: none;
      padding: 0 42px 0 20px;
      min-height: 44px;
      font-weight: 650;
      font-size: 0.95rem;
      font-variant-numeric: tabular-nums;
      cursor: pointer;
      outline: none;
    }
    option {
      background: #141a30;
      color: var(--texto);
    }
    svg {
      position: absolute;
      right: 16px;
      width: 16px;
      height: 16px;
      fill: none;
      stroke: var(--texto-2);
      stroke-width: 2;
      pointer-events: none;
    }
  `,
})
export class SelectorAnio {
  protected readonly estado = inject(EstadoReporte);
}
