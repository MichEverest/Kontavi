import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { RegistrarWallet, ResultadoImportacion, Wallet } from '../modelos/modelos';

const API = environment.apiUrl;

@Injectable({ providedIn: 'root' })
export class ServicioWallets {
  private readonly http = inject(HttpClient);

  listar(): Observable<Wallet[]> {
    return this.http.get<Wallet[]>(`${API}/wallets`);
  }

  registrar(peticion: RegistrarWallet): Observable<Wallet> {
    return this.http.post<Wallet>(`${API}/wallets`, peticion);
  }

  sincronizar(id: string): Observable<ResultadoImportacion> {
    return this.http.post<ResultadoImportacion>(`${API}/wallets/${id}/sincronizar`, null);
  }

  eliminar(id: string): Observable<void> {
    return this.http.delete<void>(`${API}/wallets/${id}`);
  }
}
