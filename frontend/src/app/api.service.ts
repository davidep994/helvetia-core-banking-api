import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Account, Customer, ExchangeRate, LoginResponse, Page,
  StandingOrder, StatementEntry, TransferResponse,
} from './models';

const API_BASE = window.location.hostname === 'localhost'
  ? 'http://localhost:8081'
  : 'https://helvetia-core-banking-api.onrender.com';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);

  get token(): string | null {
    return localStorage.getItem('helvetia-token');
  }

  get customer(): Customer | null {
    const raw = localStorage.getItem('helvetia-customer');
    return raw ? JSON.parse(raw) as Customer : null;
  }

  login(email: string, password: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${API_BASE}/api/auth/login`, { email, password });
  }

  saveSession(response: LoginResponse): void {
    localStorage.setItem('helvetia-token', response.accessToken);
    localStorage.setItem('helvetia-customer', JSON.stringify(response.customer));
  }

  logout(): void {
    localStorage.removeItem('helvetia-token');
    localStorage.removeItem('helvetia-customer');
  }

  accounts(): Observable<Account[]> {
    const customer = this.customer;
    return this.http.get<Account[]>(
      `${API_BASE}/api/accounts?customerId=${customer?.id}`);
  }

  statement(iban: string): Observable<Page<StatementEntry>> {
    return this.http.get<Page<StatementEntry>>(
      `${API_BASE}/api/accounts/${iban}/statement?size=20`);
  }

  statementCsv(iban: string): Observable<Blob> {
    return this.http.get(`${API_BASE}/api/accounts/${iban}/statement.csv`,
      { responseType: 'blob' });
  }

  transfer(sourceIban: string, destinationIban: string, amount: number,
           description: string): Observable<TransferResponse> {
    return this.http.post<TransferResponse>(`${API_BASE}/api/transfers`,
      { sourceIban, destinationIban, amount, description },
      { headers: this.idempotencyHeaders() });
  }

  rates(): Observable<ExchangeRate[]> {
    return this.http.get<ExchangeRate[]>(`${API_BASE}/api/fx/rates`);
  }

  convert(sourceIban: string, destinationIban: string, amount: number,
          description: string): Observable<TransferResponse> {
    return this.http.post<TransferResponse>(`${API_BASE}/api/fx/conversions`,
      { sourceIban, destinationIban, amount, description },
      { headers: this.idempotencyHeaders() });
  }

  standingOrders(): Observable<StandingOrder[]> {
    return this.http.get<StandingOrder[]>(`${API_BASE}/api/standing-orders`);
  }

  createStandingOrder(sourceIban: string, destinationIban: string, amount: number,
                      description: string, dayOfMonth: number): Observable<StandingOrder> {
    return this.http.post<StandingOrder>(`${API_BASE}/api/standing-orders`,
      { sourceIban, destinationIban, amount, description, dayOfMonth });
  }

  cancelStandingOrder(id: number): Observable<StandingOrder> {
    return this.http.delete<StandingOrder>(`${API_BASE}/api/standing-orders/${id}`);
  }

  private idempotencyHeaders(): HttpHeaders {
    return new HttpHeaders({ 'Idempotency-Key': crypto.randomUUID() });
  }
}
