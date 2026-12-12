import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { DetalleReservaPayload } from '../models/reserva.models';

@Injectable({
  providedIn: 'root'
})
export class ReservaService {
  private apiUrl = `${environment.apiUrl}/mis-reserva`;
  private catalogoUrl = `${environment.apiUrl}/catalogo`;

  constructor(private http: HttpClient) {}

  obtenerMisReservas(perPage: number = 50): Observable<any> {
    const params = new HttpParams().set('per_page', perPage.toString());
    return this.http.get<any>(this.apiUrl, { params });
  }

  crearReserva(fecha: string, plazo: string, detalles: DetalleReservaPayload[]): Observable<any> {
    return this.http.post<any>(this.apiUrl, { fecha, plazo, detalles });
  }

  actualizarReserva(id: number, datos: { fecha?: string; plazo?: string; detalles?: DetalleReservaPayload[] }): Observable<any> {
    return this.http.put<any>(`${this.apiUrl}/${id}`, datos);
  }

  cancelarReserva(id: number): Observable<any> {
    return this.http.delete<any>(`${this.apiUrl}/${id}`);
  }

  obtenerReservasGestion(estado: number = 1): Observable<any> {
    return this.http.get<any>(`${environment.apiUrl}/reservas`, { params: new HttpParams().set('estado', estado) });
  }

  decidirReserva(id: number, num_estado: 2 | 3): Observable<any> {
    return this.http.patch<any>(`${environment.apiUrl}/reservas/${id}/estado`, { num_estado });
  }

  obtenerEstados(): Observable<any> {
    return this.http.get<any>(`${environment.apiUrl}/reservas/estados`);
  }

  obtenerTiposElemento(): Observable<any> {
    return this.http.get<any>(`${this.catalogoUrl}/tipos-elemento`);
  }

  obtenerElementosDisponibles(search: string = '', tipo: string = ''): Observable<any> {
    let params = new HttpParams();
    if (search) params = params.set('search', search);
    if (tipo) params = params.set('tipo', tipo);
    return this.http.get<any>(`${this.catalogoUrl}/elementos-disponibles`, { params });
  }

  obtenerAccesoriosDisponibles(search: string = '', tipo: string = ''): Observable<any> {
    let params = new HttpParams();
    if (search) params = params.set('search', search);
    if (tipo) params = params.set('tipo', tipo);
    return this.http.get<any>(`${this.catalogoUrl}/accesorios-disponibles`, { params });
  }
}
