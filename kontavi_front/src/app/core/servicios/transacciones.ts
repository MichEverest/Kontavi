import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Transaccion } from '../modelos/modelos';

const API = environment.apiUrl;

@Injectable({ providedIn: 'root' })
export class ServicioTransacciones {
  private readonly http = inject(HttpClient);

  listar(anio?: number): Observable<Transaccion[]> {
    const params = anio ? new HttpParams().set('anio', anio) : undefined;
    return this.http.get<Transaccion[]>(`${API}/transacciones`, { params });
  }
}
