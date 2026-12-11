import { ChangeDetectionStrategy, Component, computed, inject, input, model } from '@angular/core';
import { ServicioNotificaciones } from '../../core/servicios/notificaciones';
import { BordeLiquido } from '../directivas/borde-liquido';

export interface Opcion<T> {
  valor: T;
  etiqueta: string;
}

@Component({
  selector: 'kv-segmentado',
  changeDetection: ChangeDetectionStrategy.OnPush,
  hostDirectives: [BordeLiquido],
  host: { role: 'radiogroup', '[style.--n]': 'opciones().length', '[style.--i]': 'indice()' },
  template: `
    <span class="pulgar" aria-hidden="true"></span>
    @for (o of opciones(); track o.valor) {
      <button type="button" role="radio" [attr.aria-checked]="o.valor === valor()" [class.activo]="o.valor === valor()" (click)="valor.set(o.valor)">
        {{ o.etiqueta }}
      </button>
    }
  `,
  styles: `
    :host {
      --liquido-altura: 4;
      --liquido-alcance: 26;
      position: relative;
      display: inline-grid;
      grid-template-columns: repeat(var(--n), 1fr);
      padding: 4px;
      border-radius: 999px;
      min-width: min(100%, calc(var(--n) * 112px));
    }
    .pulgar {
      position: absolute;
      top: 4px;
      bottom: 4px;
      left: 4px;
      width: calc((100% - 8px) / var(--n));
      border-radius: 999px;
      background: linear-gradient(180deg, color-mix(in oklab, var(--acento) 70%, white 8%), var(--acento-hondo));
      box-shadow: 0 6px 18px -6px color-mix(in oklab, var(--acento) 80%, transparent), inset 0 1px 0 rgba(255, 255, 255, 0.4);
      transform: translateX(calc(var(--i) * 100%));
      transition: transform 0.55s var(--curva-gota);
    }
    button {
      position: relative;
      border: 0;
      background: none;
      padding: 9px 16px;
      border-radius: 999px;
      color: var(--texto-2);
      font-weight: 600;
      font-size: 0.86rem;
      cursor: pointer;
      white-space: nowrap;
      transition: color 0.25s;
    }
    button.activo {
      color: white;
    }
  `,
})
export class Segmentado<T> {
  readonly opciones = input.required<Opcion<T>[]>();
  readonly valor = model.required<T>();
  protected readonly indice = computed(() => Math.max(0, this.opciones().findIndex((o) => o.valor === this.valor())));
}

let contadorCampos = 0;

@Component({
  selector: 'kv-campo',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <label [attr.for]="id" class="etiqueta">{{ etiqueta() }}</label>
    <div class="caja" [class.con-error]="!!error()">
      <input
        [id]="id"
        [type]="tipo()"
        [value]="valor()"
        [placeholder]="placeholder()"
        [attr.maxlength]="maximo() ?? null"
        [attr.aria-invalid]="!!error()"
        [attr.aria-describedby]="id + '-ayuda'"
        autocomplete="off"
        spellcheck="false"
        (input)="valor.set($any($event.target).value)"
      />
    </div>
    <small [id]="id + '-ayuda'" [class.error]="!!error()">{{ error() || ayuda() }}</small>
  `,
  styles: `
    :host {
      display: grid;
      gap: 7px;
      min-width: 0;
    }
    .caja {
      border-radius: var(--radio-m);
      background: rgba(4, 6, 14, 0.35);
      box-shadow: inset 0 1px 3px rgba(0, 0, 0, 0.5), inset 0 0 0 1px rgba(255, 255, 255, 0.07), 0 1px 0 rgba(255, 255, 255, 0.05);
      transition: box-shadow 0.25s;
    }
    .caja:focus-within {
      box-shadow: inset 0 1px 3px rgba(0, 0, 0, 0.5), inset 0 0 0 1px var(--acento), 0 0 0 4px var(--acento-tenue);
    }
    .caja.con-error {
      box-shadow: inset 0 1px 3px rgba(0, 0, 0, 0.5), inset 0 0 0 1px var(--negativo);
    }
    input {
      width: 100%;
      border: 0;
      outline: none;
      background: none;
      padding: 13px 16px;
      font-size: 0.95rem;
    }
    input::placeholder {
      color: var(--texto-3);
    }
    small {
      min-height: 1.2em;
      color: var(--texto-3);
      font-size: 0.78rem;
    }
    small.error {
      color: var(--negativo);
    }
  `,
})
export class Campo {
  readonly etiqueta = input.required<string>();
  readonly valor = model('');
  readonly placeholder = input('');
  readonly tipo = input<'text' | 'search'>('text');
  readonly ayuda = input('');
  readonly error = input<string | null>(null);
  readonly maximo = input<number>();
  protected readonly id = `kv-campo-${++contadorCampos}`;
}

@Component({
  selector: 'kv-notificaciones',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [BordeLiquido],
  template: `
    <div class="pila" aria-live="polite">
      @for (n of servicio.lista(); track n.id) {
        <div kvLiquido [kvLiquidoAltura]="0" class="aviso" [class.aviso--exito]="n.tipo === 'exito'" [class.aviso--error]="n.tipo === 'error'" role="status">
          <span class="icono" aria-hidden="true">{{ n.tipo === 'exito' ? '✓' : n.tipo === 'error' ? '!' : 'i' }}</span>
          <div>
            <strong>{{ n.titulo }}</strong>
            @if (n.detalle) {
              <p>{{ n.detalle }}</p>
            }
          </div>
          <button type="button" aria-label="Cerrar" (click)="servicio.cerrar(n.id)">×</button>
        </div>
      }
    </div>
  `,
  styles: `
    .pila {
      position: fixed;
      right: 20px;
      bottom: 20px;
      z-index: 50;
      display: grid;
      gap: 10px;
      width: min(380px, calc(100vw - 40px));
    }
    .aviso {
      display: grid;
      grid-template-columns: auto 1fr auto;
      gap: 12px;
      align-items: start;
      padding: 14px 14px 14px 16px;
      border-radius: 20px;
      animation: entrar 0.5s var(--curva-gota);
    }
    .icono {
      display: grid;
      place-items: center;
      width: 26px;
      height: 26px;
      border-radius: 50%;
      font-weight: 800;
      font-size: 0.85rem;
      background: var(--acento-suave);
      color: var(--acento-claro);
    }
    .aviso--exito .icono {
      background: color-mix(in oklab, var(--positivo) 22%, transparent);
      color: var(--positivo);
    }
    .aviso--error .icono {
      background: color-mix(in oklab, var(--negativo) 22%, transparent);
      color: var(--negativo);
    }
    strong {
      font-size: 0.9rem;
    }
    p {
      color: var(--texto-2);
      font-size: 0.82rem;
      margin-top: 2px;
      overflow-wrap: anywhere;
    }
    button {
      border: 0;
      background: none;
      color: var(--texto-3);
      font-size: 1.2rem;
      line-height: 1;
      cursor: pointer;
    }
    @keyframes entrar {
      from {
        opacity: 0;
        transform: translateY(16px) scale(0.94);
      }
    }
  `,
})
export class Notificaciones {
  protected readonly servicio = inject(ServicioNotificaciones);
}
