import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Exchange, ResultadoImportacion } from '../modelos/modelos';

const API = environment.apiUrl;

@Injectable({ providedIn: 'root' })
export class ServicioImportaciones {
  private readonly http = inject(HttpClient);

  importar(exchange: Exchange, archivo: File): Observable<ResultadoImportacion> {
    const datos = new FormData();
    datos.append('archivo', archivo, archivo.name);
    return this.http.post<ResultadoImportacion>(`${API}/importaciones/${exchange}`, datos);
  }
}
