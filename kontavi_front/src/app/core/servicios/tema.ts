import { DOCUMENT } from '@angular/common';
import { Injectable, effect, inject, signal } from '@angular/core';

export interface AcentoPredefinido {
  nombre: string;
  color: string;
}

const CLAVE = 'kontavi.acento';

@Injectable({ providedIn: 'root' })
export class ServicioTema {
  private readonly documento = inject(DOCUMENT);

  readonly predefinidos: AcentoPredefinido[] = [
    { nombre: 'Glaciar', color: '#6d8bff' },
    { nombre: 'Laguna', color: '#2fd3c5' },
    { nombre: 'Amatista', color: '#a77bff' },
    { nombre: 'Coral', color: '#ff7a8a' },
    { nombre: 'Ámbar', color: '#ffb54d' },
    { nombre: 'Musgo', color: '#7ad36b' },
  ];

  readonly acento = signal<string>(this.leerGuardado());

  constructor() {
    effect(() => {
      const color = this.acento();
      this.documento.documentElement.style.setProperty('--acento', color);
      this.documento.querySelector('meta[name="theme-color"]')?.setAttribute('content', color);
      try {
        localStorage.setItem(CLAVE, color);
      } catch {
      }
    });
  }

  cambiar(color: string): void {
    if (/^#[0-9a-f]{6}$/i.test(color)) this.acento.set(color.toLowerCase());
  }

  private leerGuardado(): string {
    try {
      const guardado = localStorage.getItem(CLAVE);
      if (guardado && /^#[0-9a-f]{6}$/i.test(guardado)) return guardado;
    } catch {
    }
    return this.predefinidos[0].color;
  }
}
