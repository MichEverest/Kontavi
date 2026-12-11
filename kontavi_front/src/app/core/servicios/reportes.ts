import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { FormatoExportacion, MetodoCosteo, Reporte } from '../modelos/modelos';

const API = environment.apiUrl;

@Injectable({ providedIn: 'root' })
export class ServicioReportes {
  private readonly http = inject(HttpClient);

  obtener(anio: number, metodo: MetodoCosteo): Observable<Reporte> {
    return this.http.get<Reporte>(`${API}/reportes/${anio}`, { params: { metodo } });
  }

  exportar(anio: number, metodo: MetodoCosteo, formato: FormatoExportacion): Observable<Blob> {
    return this.http.get(`${API}/reportes/${anio}/exportar`, { params: { metodo, formato }, responseType: 'blob' });
  }
}
