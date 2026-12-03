import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { NewTask, TaskItem, TaskStatus } from './task.model';

/** Thin HTTP client for /api/tasks. Authentication is added by the auth interceptor. */
@Injectable({ providedIn: 'root' })
export class TaskApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/tasks';

  list(): Observable<TaskItem[]> {
    return this.http.get<TaskItem[]>(this.baseUrl);
  }

  create(task: NewTask): Observable<TaskItem> {
    return this.http.post<TaskItem>(this.baseUrl, task);
  }

  setStatus(id: string, status: TaskStatus): Observable<TaskItem> {
    return this.http.patch<TaskItem>(`${this.baseUrl}/${encodeURIComponent(id)}/status`, { status });
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${encodeURIComponent(id)}`);
  }
}
