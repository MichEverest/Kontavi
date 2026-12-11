import { DOCUMENT } from '@angular/common';
import { AfterViewInit, DestroyRef, Directive, ElementRef, inject, input } from '@angular/core';

interface PuntoBase {
  x: number;
  y: number;

  nx: number;
  ny: number;
}

const SVG_NS = 'http://www.w3.org/2000/svg';
let contadorGradientes = 0;

@Directive({
  selector: '[kvLiquido]',
  host: { class: 'liquido' },
})
export class BordeLiquido implements AfterViewInit {
  readonly radio = input<number | undefined>(undefined, { alias: 'kvLiquidoRadio' });

  readonly altura = input<number | undefined>(undefined, { alias: 'kvLiquidoAltura' });

  readonly alcance = input<number | undefined>(undefined, { alias: 'kvLiquidoAlcance' });

  readonly estatico = input(false, { alias: 'kvLiquidoEstatico' });

  private readonly anfitrion: HTMLElement = inject(ElementRef).nativeElement;
  private readonly documento = inject(DOCUMENT);
  private readonly destruir = inject(DestroyRef);

  private superficie!: HTMLDivElement;
  private trazo!: SVGPathElement;
  private svg!: SVGSVGElement;

  private radioPx = 30;
  private alturaPx = 9;
  private sigma = 46;

  private ancho = 0;
  private alto = 0;
  private margen = 0;
  private base: PuntoBase[] = [];

  private amplitud = 0;
  private amplitudObjetivo = 0;
  private cursor = { x: 0, y: 0 };
  private cursorObjetivo = { x: 0, y: 0 };
  private cuadro = 0;
  private reposo = '';

  ngAfterViewInit(): void {
    this.resolverParametros();
    this.margen = this.alturaPx + 3;
    this.crearCapas();

    const observador = new ResizeObserver(() => this.medir());
    observador.observe(this.anfitrion);
    this.medir();

    const ventana = this.documento.defaultView;
    const movimientoReducido = ventana?.matchMedia('(prefers-reduced-motion: reduce)').matches ?? false;
    if (!ventana || movimientoReducido || this.estatico()) {
      this.destruir.onDestroy(() => observador.disconnect());
      return;
    }

    const alMover = (e: PointerEvent) => this.alMover(e);
    const alSalir = () => this.soltar();
    ventana.addEventListener('pointermove', alMover, { passive: true });
    this.documento.addEventListener('pointerleave', alSalir);
    ventana.addEventListener('blur', alSalir);

    this.destruir.onDestroy(() => {
      observador.disconnect();
      ventana.removeEventListener('pointermove', alMover);
      this.documento.removeEventListener('pointerleave', alSalir);
      ventana.removeEventListener('blur', alSalir);
      cancelAnimationFrame(this.cuadro);
    });
  }

  private resolverParametros(): void {
    const estilo = getComputedStyle(this.anfitrion);
    const css = (nombre: string) => {
      const v = parseFloat(estilo.getPropertyValue(nombre));
      return Number.isFinite(v) ? v : undefined;
    };
    this.radioPx = this.radio() ?? (parseFloat(estilo.borderTopLeftRadius) || 30);
    this.alturaPx = this.altura() ?? css('--liquido-altura') ?? 9;
    this.sigma = this.alcance() ?? css('--liquido-alcance') ?? 46;
  }

  private crearCapas(): void {
    const sombra = this.documento.createElement('div');
    sombra.className = 'liquido-sombra';

    this.superficie = this.documento.createElement('div');
    this.superficie.className = 'liquido-superficie';

    this.svg = this.documento.createElementNS(SVG_NS, 'svg');
    this.svg.classList.add('liquido-borde');
    this.svg.setAttribute('aria-hidden', 'true');
    const id = `kv-brillo-${++contadorGradientes}`;
    this.svg.innerHTML = `
      <defs>
        <linearGradient id="${id}" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stop-color="rgba(255,255,255,0.55)"/>
          <stop offset="0.12" stop-color="rgba(255,255,255,0.16)"/>
          <stop offset="0.6" stop-color="rgba(255,255,255,0.06)"/>
          <stop offset="1" stop-color="rgba(255,255,255,0.12)"/>
        </linearGradient>
      </defs>
      <path fill="none" stroke="url(#${id})" stroke-width="1" vector-effect="non-scaling-stroke"/>`;
    this.trazo = this.svg.querySelector('path')!;

    this.anfitrion.prepend(sombra, this.superficie, this.svg);
    this.anfitrion.style.setProperty('--liquido-margen', `${this.margen}px`);
  }

  private medir(): void {
    this.ancho = this.anfitrion.offsetWidth;
    this.alto = this.anfitrion.offsetHeight;
    if (!this.ancho || !this.alto) return;
    const r = Math.min(this.radioPx, this.ancho / 2, this.alto / 2);
    this.anfitrion.style.setProperty('--liquido-radio', `${r}px`);
    const total = { w: this.ancho + 2 * this.margen, h: this.alto + 2 * this.margen };
    this.svg.setAttribute('viewBox', `0 0 ${total.w} ${total.h}`);
    this.svg.setAttribute('width', `${total.w}`);
    this.svg.setAttribute('height', `${total.h}`);
    this.base = muestrearPerimetro(this.margen, this.margen, this.ancho, this.alto, r);
    this.reposo = trazar(this.base, () => 0);
    this.pintar();
  }

  private alMover(e: PointerEvent): void {
    const caja = this.anfitrion.getBoundingClientRect();
    const x = e.clientX - caja.left;
    const y = e.clientY - caja.top;
    const holgura = this.sigma * 1.4;
    const cerca = x > -holgura && y > -holgura && x < caja.width + holgura && y < caja.height + holgura;

    if (!cerca) {
      if (this.amplitudObjetivo !== 0) this.soltar();
      return;
    }
    this.cursorObjetivo = { x: x + this.margen, y: y + this.margen };
    if (this.amplitudObjetivo === 0) this.cursor = { ...this.cursorObjetivo };
    this.amplitudObjetivo = this.alturaPx;
    this.anfitrion.style.setProperty('--liquido-mx', `${x + this.margen}px`);
    this.anfitrion.style.setProperty('--liquido-my', `${y + this.margen}px`);
    this.animar();
  }

  private soltar(): void {
    this.amplitudObjetivo = 0;
    this.animar();
  }

  private animar(): void {
    if (this.cuadro) return;
    const paso = () => {
      this.amplitud += (this.amplitudObjetivo - this.amplitud) * 0.16;
      this.cursor.x += (this.cursorObjetivo.x - this.cursor.x) * 0.32;
      this.cursor.y += (this.cursorObjetivo.y - this.cursor.y) * 0.32;
      this.pintar();

      const quieto =
        Math.abs(this.amplitudObjetivo - this.amplitud) < 0.04 &&
        Math.abs(this.cursorObjetivo.x - this.cursor.x) < 0.3 &&
        Math.abs(this.cursorObjetivo.y - this.cursor.y) < 0.3;
      if (quieto) {
        this.amplitud = this.amplitudObjetivo;
        this.pintar();
        this.cuadro = 0;
        return;
      }
      this.cuadro = requestAnimationFrame(paso);
    };
    this.cuadro = requestAnimationFrame(paso);
  }

  private pintar(): void {
    if (!this.base.length) return;
    const intensidad = this.alturaPx ? this.amplitud / this.alturaPx : 0;
    this.anfitrion.style.setProperty('--liquido-intensidad', intensidad.toFixed(3));

    let d = this.reposo;
    if (this.amplitud > 0.05) {
      const dosSigma2 = 2 * this.sigma ** 2;
      const { x: cx, y: cy } = this.cursor;
      const a = this.amplitud;
      d = trazar(this.base, (p) => {
        const dx = p.x - cx;
        const dy = p.y - cy;
        return a * Math.exp(-(dx * dx + dy * dy) / dosSigma2);
      });
    }
    this.superficie.style.clipPath = `path('${d}')`;
    this.trazo.setAttribute('d', d);
  }
}

export function muestrearPerimetro(x0: number, y0: number, w: number, h: number, r: number): PuntoBase[] {
  const puntos: PuntoBase[] = [];
  const PASO = 3;
  const x1 = x0 + w;
  const y1 = y0 + h;

  const lado = (ax: number, ay: number, bx: number, by: number, nx: number, ny: number) => {
    const largo = Math.hypot(bx - ax, by - ay);
    const n = Math.max(1, Math.ceil(largo / PASO));
    for (let i = 0; i < n; i++) {
      const t = i / n;
      puntos.push({ x: ax + (bx - ax) * t, y: ay + (by - ay) * t, nx, ny });
    }
  };
  const arco = (cx: number, cy: number, desde: number) => {
    if (r <= 0) return;
    const n = Math.max(4, Math.ceil((Math.PI / 2) * r / PASO));
    for (let i = 0; i < n; i++) {
      const ang = desde + (Math.PI / 2) * (i / n);
      const c = Math.cos(ang);
      const s = Math.sin(ang);
      puntos.push({ x: cx + r * c, y: cy + r * s, nx: c, ny: s });
    }
  };

  lado(x0 + r, y0, x1 - r, y0, 0, -1);
  arco(x1 - r, y0 + r, -Math.PI / 2);
  lado(x1, y0 + r, x1, y1 - r, 1, 0);
  arco(x1 - r, y1 - r, 0);
  lado(x1 - r, y1, x0 + r, y1, 0, 1);
  arco(x0 + r, y1 - r, Math.PI / 2);
  lado(x0, y1 - r, x0, y0 + r, -1, 0);
  arco(x0 + r, y0 + r, Math.PI);
  return puntos;
}

function trazar(puntos: PuntoBase[], desplazamiento: (p: PuntoBase) => number): string {
  let d = '';
  for (let i = 0; i < puntos.length; i++) {
    const p = puntos[i];
    const k = desplazamiento(p);
    d += `${i === 0 ? 'M' : 'L'}${(p.x + p.nx * k).toFixed(2)} ${(p.y + p.ny * k).toFixed(2)}`;
  }
  return d + 'Z';
}
