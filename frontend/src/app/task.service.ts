import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Observable } from 'rxjs';
import { NewTask, TaskItem, TaskStatus } from './task.model';

@Injectable({ providedIn: 'root' })
export class TaskService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/tasks';
  private headers(): HttpHeaders { const token = sessionStorage.getItem('task-token'); return token ? new HttpHeaders({ Authorization: `Bearer ${token}` }) : new HttpHeaders(); }
  list(): Observable<TaskItem[]> { return this.http.get<TaskItem[]>(this.baseUrl, { headers: this.headers() }); }
  create(task: NewTask): Observable<TaskItem> { return this.http.post<TaskItem>(this.baseUrl, task, { headers: this.headers() }); }
  setStatus(id: string, status: TaskStatus): Observable<TaskItem> {
    return this.http.patch<TaskItem>(`${this.baseUrl}/${encodeURIComponent(id)}/status`, { status }, { headers: this.headers() });
  }
  delete(id: string): Observable<void> { return this.http.delete<void>(`${this.baseUrl}/${encodeURIComponent(id)}`, { headers: this.headers() }); }
  authenticate(email: string, password: string, register: boolean) { return this.http.post<{token:string}>(`/api/auth/${register ? 'register' : 'login'}`, { email, password }); }
}
