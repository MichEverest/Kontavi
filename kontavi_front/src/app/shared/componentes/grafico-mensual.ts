import { ChangeDetectionStrategy, Component, DestroyRef, ElementRef, afterNextRender, computed, inject, input, signal, viewChild } from '@angular/core';
import { CopPipe } from '../pipes/pipes';

const MESES = ['Ene', 'Feb', 'Mar', 'Abr', 'May', 'Jun', 'Jul', 'Ago', 'Sep', 'Oct', 'Nov', 'Dic'];
const MESES_LARGOS = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];

interface Barra {
  mes: number;
  valor: number;
  x: number;
  ancho: number;
  d: string;
  positiva: boolean;
}

@Component({
  selector: 'kv-grafico-mensual',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CopPipe],
  template: `
    <div class="lienzo" #lienzo (pointerleave)="activo.set(null)">
      <svg [attr.viewBox]="'0 0 ' + ANCHO() + ' ' + ALTO()" role="img" [attr.aria-label]="resumenAccesible()">
        @for (g of guias(); track g.y) {
          <line class="guia" x1="0" [attr.x2]="ANCHO()" [attr.y1]="g.y" [attr.y2]="g.y" />
        }
        <line class="cero" x1="0" [attr.x2]="ANCHO()" [attr.y1]="ceroY()" [attr.y2]="ceroY()" />
        @for (b of barras(); track b.mes) {
          <path class="barra" [class.negativa]="!b.positiva" [class.atenuada]="activo() !== null && activo() !== b.mes" [attr.d]="b.d" />
          <rect
            class="zona"
            [attr.x]="b.x - (PASO() - b.ancho) / 2"
            y="0"
            [attr.width]="PASO()"
            [attr.height]="ALTO()"
            (pointerenter)="activo.set(b.mes)"
          />
        }
      </svg>
      <div class="ejes-y" aria-hidden="true">
        @for (g of guias(); track g.y) {
          <span [style.top.px]="g.y">{{ g.valor | cop: 'compacto' }}</span>
        }
      </div>
      @if (detalle(); as d) {
        <div class="tooltip" [style.left]="'calc(54px + ' + d.fraccion + ' * (100% - 54px))'" [class.abajo]="!d.positiva">
          <span class="etiqueta">{{ d.mes }}</span>
          <strong class="cifra">{{ d.valor | cop: 'signo' }}</strong>
          <span>{{ d.valor > 0 ? 'Ganancia' : d.valor < 0 ? 'Pérdida' : 'Sin ventas' }}</span>
        </div>
      }
    </div>
    <div class="meses" aria-hidden="true">
      @for (m of MESES; track m; let i = $index) {
        <span [class.activo]="activo() === i">{{ m }}</span>
      }
    </div>
    <table class="sr-only">
      <caption>Ganancia o pérdida realizada por mes</caption>
      <tbody>
        @for (v of valores(); track $index) {
          <tr>
            <th scope="row">{{ MESES_LARGOS[$index] }}</th>
            <td>{{ v | cop: 'signo' }}</td>
          </tr>
        }
      </tbody>
    </table>
  `,
  styles: `
    :host {
      display: block;
    }
    .lienzo {
      position: relative;
      height: clamp(170px, 26vw, 230px);
      padding-left: 54px;
    }
    svg {
      display: block;
      width: 100%;
      height: 100%;
      overflow: visible;
    }
    .guia {
      stroke: rgba(255, 255, 255, 0.06);
      stroke-width: 1;
      vector-effect: non-scaling-stroke;
    }
    .cero {
      stroke: rgba(255, 255, 255, 0.22);
      stroke-width: 1;
      vector-effect: non-scaling-stroke;
    }
    .barra {
      fill: var(--positivo);
      transition: opacity 0.2s, d 0.8s var(--curva-suave);
    }
    .barra.negativa {
      fill: var(--negativo);
    }
    .barra.atenuada {
      opacity: 0.35;
    }
    .zona {
      fill: transparent;
      cursor: crosshair;
    }
    .ejes-y {
      position: absolute;
      inset: 0 auto 0 0;
      width: 50px;
      font-size: 0.7rem;
      color: var(--texto-3);
      font-variant-numeric: tabular-nums;
    }
    .ejes-y span {
      position: absolute;
      right: 0;
      transform: translateY(-50%);
      white-space: nowrap;
    }
    .meses {
      display: grid;
      grid-template-columns: repeat(12, 1fr);
      margin: 8px 0 0 54px;
      font-size: 0.72rem;
      color: var(--texto-3);
      text-align: center;
    }
    .meses .activo {
      color: var(--texto);
      font-weight: 600;
    }
    .tooltip {
      position: absolute;
      top: 4px;
      transform: translateX(-50%);
      display: grid;
      gap: 1px;
      min-width: 140px;
      padding: 10px 14px;
      border-radius: 14px;
      background: rgba(14, 18, 34, 0.82);
      backdrop-filter: blur(14px);
      -webkit-backdrop-filter: blur(14px);
      box-shadow: 0 12px 28px -10px rgba(0, 0, 0, 0.7), inset 0 1px 0 rgba(255, 255, 255, 0.14);
      font-size: 0.8rem;
      color: var(--texto-2);
      pointer-events: none;
      z-index: 2;
    }
    .tooltip.abajo {
      top: auto;
      bottom: 4px;
    }
    .tooltip strong {
      color: var(--texto);
      font-size: 0.98rem;
    }
  `,
})
export class GraficoMensual {
  readonly valores = input.required<number[]>();

  protected readonly ANCHO = signal(600);
  protected readonly ALTO = signal(200);
  protected readonly PASO = computed(() => this.ANCHO() / 12);
  private readonly lienzo = viewChild.required<ElementRef<HTMLElement>>('lienzo');

  constructor() {
    const destruir = inject(DestroyRef);
    afterNextRender(() => {
      const elemento = this.lienzo().nativeElement;
      const observador = new ResizeObserver(() => {
        const estilo = getComputedStyle(elemento);
        this.ANCHO.set(Math.max(120, elemento.clientWidth - parseFloat(estilo.paddingLeft)));
        this.ALTO.set(Math.max(80, elemento.clientHeight));
      });
      observador.observe(elemento);
      destruir.onDestroy(() => observador.disconnect());
    });
  }
  protected readonly MESES = MESES;
  protected readonly MESES_LARGOS = MESES_LARGOS;
  protected readonly activo = signal<number | null>(null);

  private readonly escala = computed(() => {
    const v = this.valores();
    const max = Math.max(0, ...v);
    const min = Math.min(0, ...v);
    const rango = max - min || 1;
    const margen = 14;
    const util = this.ALTO() - 2 * margen;
    return {
      y: (valor: number) => margen + ((max - valor) / rango) * util,
      max,
      min,
    };
  });

  protected readonly ceroY = computed(() => this.escala().y(0));

  protected readonly guias = computed(() => {
    const { max, min, y } = this.escala();
    const guias = [max, min].filter((v) => v !== 0).map((valor) => ({ valor, y: y(valor) }));
    return [{ valor: 0, y: y(0) }, ...guias];
  });

  protected readonly barras = computed<Barra[]>(() => {
    const { y } = this.escala();
    const cero = y(0);
    const paso = this.PASO();
    const ancho = Math.min(paso * 0.56, 34);
    return this.valores().map((valor, mes) => {
      const x = mes * paso + (paso - ancho) / 2;
      const yv = y(valor);
      const positiva = valor >= 0;
      return { mes, valor, x, ancho, positiva, d: barraRedondeada(x, ancho, cero, yv, 4) };
    });
  });

  protected readonly detalle = computed(() => {
    const i = this.activo();
    if (i === null) return null;
    const valor = this.valores()[i];
    return { mes: `${MESES_LARGOS[i]}`, valor, positiva: valor >= 0, fraccion: (i + 0.5) / 12 };
  });

  protected readonly resumenAccesible = computed(() => {
    const total = this.valores().reduce((a, b) => a + b, 0);
    return `Ganancia mensual realizada; total del año ${total >= 0 ? 'positivo' : 'negativo'}. Detalle en la tabla.`;
  });
}

function barraRedondeada(x: number, w: number, cero: number, y: number, r: number): string {
  const alto = Math.abs(cero - y);
  if (alto < 0.5) return `M${x} ${cero}h${w}v0.5h${-w}Z`;
  const rr = Math.min(r, alto, w / 2);
  if (y < cero) {
    return `M${x} ${cero}V${y + rr}Q${x} ${y} ${x + rr} ${y}H${x + w - rr}Q${x + w} ${y} ${x + w} ${y + rr}V${cero}Z`;
  }
  return `M${x} ${cero}V${y - rr}Q${x} ${y} ${x + rr} ${y}H${x + w - rr}Q${x + w} ${y} ${x + w} ${y - rr}V${cero}Z`;
}
