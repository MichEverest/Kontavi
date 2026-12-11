import { ChangeDetectionStrategy, Component } from '@angular/core';

@Component({
  selector: 'kv-fondo-liquido',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true' },
  template: `
    <div class="mancha m1"></div>
    <div class="mancha m2"></div>
    <div class="mancha m3"></div>
    <div class="mancha m4"></div>
    <div class="grano"></div>
  `,
  styles: `
    :host {
      position: fixed;
      inset: 0;
      z-index: -10;
      overflow: hidden;
      background:
        radial-gradient(120% 80% at 50% -10%, color-mix(in oklab, var(--acento) 16%, var(--fondo-2)) 0%, transparent 60%),
        linear-gradient(180deg, var(--fondo-1) 0%, var(--fondo-0) 70%);
    }
    .mancha {
      position: absolute;
      border-radius: 50%;
      filter: blur(90px);
      opacity: 0.55;
      will-change: transform;
      transition: background 1.2s;
    }
    .m1 {
      width: 46vmax;
      height: 46vmax;
      left: -12vmax;
      top: -10vmax;
      background: var(--acento);
      animation: derivar-1 68s ease-in-out infinite alternate;
    }
    .m2 {
      width: 40vmax;
      height: 40vmax;
      right: -14vmax;
      top: 12vh;
      background: color-mix(in oklch shorter hue, var(--acento) 55%, #ff4fb8);
      animation: derivar-2 82s ease-in-out infinite alternate;
    }
    .m3 {
      width: 38vmax;
      height: 38vmax;
      left: 18vw;
      bottom: -18vmax;
      background: color-mix(in oklch shorter hue, var(--acento) 50%, #1fe0c0);
      opacity: 0.4;
      animation: derivar-3 95s ease-in-out infinite alternate;
    }
    .m4 {
      width: 24vmax;
      height: 24vmax;
      right: 12vw;
      bottom: 4vh;
      background: color-mix(in oklab, var(--acento) 40%, #ffffff);
      opacity: 0.22;
      animation: derivar-1 74s ease-in-out infinite alternate-reverse;
    }
    .grano {
      position: absolute;
      inset: -50%;
      opacity: 0.06;
      background-image: url("data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' width='160' height='160'><filter id='n'><feTurbulence type='fractalNoise' baseFrequency='0.9' numOctaves='2' stitchTiles='stitch'/></filter><rect width='100%' height='100%' filter='url(%23n)'/></svg>");
    }
    @keyframes derivar-1 {
      to {
        transform: translate(22vw, 18vh) scale(1.15);
      }
    }
    @keyframes derivar-2 {
      to {
        transform: translate(-26vw, 22vh) scale(0.85);
      }
    }
    @keyframes derivar-3 {
      to {
        transform: translate(16vw, -24vh) scale(1.2);
      }
    }
    @media (max-width: 720px) {
      .mancha {
        filter: blur(60px);
      }
    }
  `,
})
export class FondoLiquido {}
