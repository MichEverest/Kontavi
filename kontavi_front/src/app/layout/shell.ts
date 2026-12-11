import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Notificaciones } from '../shared/componentes/controles';
import { BordeLiquido } from '../shared/directivas/borde-liquido';
import { FondoLiquido } from './fondo-liquido';
import { SelectorAcento } from './selector-acento';

interface Enlace {
  ruta: string;
  etiqueta: string;
  icono: string;
}

@Component({
  selector: 'kv-shell',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, BordeLiquido, FondoLiquido, SelectorAcento, Notificaciones],
  template: `
    <kv-fondo-liquido />
    <a class="saltar" href="#contenido">Saltar al contenido</a>

    <header kvLiquido class="barra">
      <a routerLink="/" class="marca" aria-label="Kontavi, inicio">
        <span class="gota" aria-hidden="true"></span>
        <span>Kontavi</span>
      </a>
      <nav aria-label="Principal">
        @for (e of enlaces; track e.ruta) {
          <a [routerLink]="e.ruta" routerLinkActive="activo" [routerLinkActiveOptions]="{ exact: e.ruta === '/' }" #rla="routerLinkActive" [attr.aria-current]="rla.isActive ? 'page' : null">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path [attr.d]="e.icono" /></svg>
            <span>{{ e.etiqueta }}</span>
          </a>
        }
      </nav>
      <kv-selector-acento />
    </header>

    <main id="contenido">
      <router-outlet />
    </main>

    <footer>
      Kontavi organiza y calcula; no presenta declaraciones ante la DIAN ni reemplaza la asesoría de un contador.
    </footer>

    <kv-notificaciones />
  `,
  styles: `
    :host {
      display: block;
      min-height: 100dvh;
      padding: 18px clamp(12px, 3vw, 36px) 40px;
    }
    .saltar {
      position: absolute;
      left: -999px;
    }
    .saltar:focus {
      left: 16px;
      top: 16px;
      z-index: 100;
    }
    .barra {
      --liquido-altura: 6;
      position: sticky;
      top: 14px;
      z-index: 20;
      display: flex;
      align-items: center;
      gap: 14px;
      max-width: 1240px;
      margin: 0 auto 28px;
      padding: 8px 8px 8px 18px;
      border-radius: 999px;
    }
    .marca {
      display: flex;
      align-items: center;
      gap: 10px;
      color: var(--texto);
      font-weight: 700;
      font-size: 1.06rem;
      letter-spacing: -0.02em;
    }
    .gota {
      width: 22px;
      height: 22px;
      border-radius: 50% 50% 50% 0;
      transform: rotate(-45deg);
      background: radial-gradient(circle at 70% 30%, white 0 8%, transparent 30%), linear-gradient(135deg, var(--acento-claro), var(--acento-hondo));
      box-shadow: 0 0 18px var(--acento-suave);
    }
    nav {
      display: flex;
      gap: 4px;
      margin-left: auto;
      overflow-x: auto;
      scrollbar-width: none;
    }
    nav a {
      display: flex;
      align-items: center;
      gap: 8px;
      padding: 9px 16px;
      border-radius: 999px;
      color: var(--texto-2);
      font-weight: 550;
      font-size: 0.9rem;
      white-space: nowrap;
      transition: color 0.25s, background 0.35s;
    }
    nav a:hover {
      color: var(--texto);
    }
    nav a.activo {
      color: var(--texto);
      background: var(--acento-suave);
      box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.16), inset 0 0 0 1px color-mix(in oklab, var(--acento) 30%, transparent);
    }
    nav svg {
      width: 18px;
      height: 18px;
      fill: none;
      stroke: currentColor;
      stroke-width: 1.8;
      stroke-linecap: round;
      stroke-linejoin: round;
    }
    main {
      max-width: 1240px;
      margin: 0 auto;
    }
    footer {
      max-width: 1240px;
      margin: 48px auto 0;
      text-align: center;
      font-size: 0.78rem;
      color: var(--texto-3);
    }

    @media (max-width: 760px) {
      :host {
        padding-bottom: 110px;
      }
      .barra {
        margin-bottom: 20px;
      }
      nav {
        position: fixed;
        left: 50%;
        bottom: 14px;
        transform: translateX(-50%);
        z-index: 25;
        margin: 0;
        padding: 6px;
        border-radius: 999px;
        background: rgba(14, 18, 34, 0.62);
        backdrop-filter: blur(22px) saturate(170%);
        -webkit-backdrop-filter: blur(22px) saturate(170%);
        box-shadow: var(--sombra-vidrio), inset 0 1px 0 rgba(255, 255, 255, 0.16);
        max-width: calc(100vw - 24px);
      }
      nav a {
        flex-direction: column;
        gap: 2px;
        padding: 8px 14px;
        font-size: 0.7rem;
      }
      kv-selector-acento {
        margin-left: auto;
      }
    }
  `,
})
export class Shell {
  protected readonly enlaces: Enlace[] = [
    { ruta: '/', etiqueta: 'Resumen', icono: 'M4 13h6V4H4zM14 20h6v-9h-6zM4 20h6v-3H4zM14 7h6V4h-6z' },
    { ruta: '/wallets', etiqueta: 'Wallets', icono: 'M3 7a2 2 0 0 1 2-2h13v4M3 7v10a2 2 0 0 0 2 2h15V9H5a2 2 0 0 1-2-2zM16 14h.01' },
    { ruta: '/importar', etiqueta: 'Importar', icono: 'M12 3v12m0 0-4-4m4 4 4-4M4 17v2a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-2' },
    { ruta: '/reportes', etiqueta: 'Reportes', icono: 'M7 3h7l5 5v13H7zM14 3v5h5M10 13h6M10 17h6' },
  ];
}
