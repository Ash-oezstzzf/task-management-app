import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { NewTask, TaskItem, TaskStatus } from './task.model';

@Injectable({ providedIn: 'root' })
export class TaskService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/tasks';
  list(): Observable<TaskItem[]> { return this.http.get<TaskItem[]>(this.baseUrl); }
  create(task: NewTask): Observable<TaskItem> { return this.http.post<TaskItem>(this.baseUrl, task); }
  setStatus(id: number, status: TaskStatus): Observable<TaskItem> {
    return this.http.patch<TaskItem>(`${this.baseUrl}/${id}/status`, { status });
  }
  delete(id: number): Observable<void> { return this.http.delete<void>(`${this.baseUrl}/${id}`); }
}
