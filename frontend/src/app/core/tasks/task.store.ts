import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { TranslationKey } from '../i18n/en';
import { TaskApiService } from './task-api.service';
import { nextStatus } from './task-labels';
import { NewTask, StatusFilter, TaskItem, TaskStatus } from './task.model';

/** A logged change; the UI turns it into text in the current language. */
export interface ActivityEntry {
  id: number;
  key: 'log.added' | 'log.moved' | 'log.removed';
  title: string;
  assignee?: string;
  status?: TaskStatus;
  at: Date;
}

const MAX_ACTIVITY = 20;

/**
 * Signal-based state for the task board: the tasks, the user's filters, request state and the
 * session activity log. Components read the signals; only the store talks to the API.
 * Errors and log entries are translation keys, so they follow the user's language.
 */
@Injectable({ providedIn: 'root' })
export class TaskStore {
  private readonly api = inject(TaskApiService);

  private readonly _tasks = signal<TaskItem[]>([]);
  private readonly _loading = signal(false);
  /** True once tasks have loaded at least once, so a reload keeps showing the board. */
  private readonly _loaded = signal(false);
  private readonly _error = signal<TranslationKey | null>(null);
  private readonly _updating = signal<ReadonlySet<string>>(new Set());
  private readonly _activity = signal<ActivityEntry[]>([]);
  private activityId = 0;

  readonly tasks = this._tasks.asReadonly();
  readonly loading = this._loading.asReadonly();
  readonly loaded = this._loaded.asReadonly();
  readonly error = this._error.asReadonly();
  readonly updating = this._updating.asReadonly();
  readonly activity = this._activity.asReadonly();

  /** Free-text search over title, assignee and description. */
  readonly query = signal('');
  readonly filter = signal<StatusFilter>('ALL');

  readonly visibleTasks = computed(() => {
    const q = this.query().trim().toLowerCase();
    const filter = this.filter();
    return this._tasks().filter(
      task =>
        (filter === 'ALL' || task.status === filter) &&
        (!q || `${task.title} ${task.assignee} ${task.description ?? ''}`.toLowerCase().includes(q))
    );
  });

  readonly openCount = computed(() => this._tasks().filter(task => task.status !== 'DONE').length);
  readonly inProgressCount = computed(() => this._tasks().filter(task => task.status === 'IN_PROGRESS').length);
  readonly doneCount = computed(() => this._tasks().filter(task => task.status === 'DONE').length);

  /** Visible tasks grouped by status, in board column order. */
  readonly columns = computed(() => {
    const visible = this.visibleTasks();
    const byStatus = (status: TaskStatus) => visible.filter(task => task.status === status);
    return { TODO: byStatus('TODO'), IN_PROGRESS: byStatus('IN_PROGRESS'), DONE: byStatus('DONE') };
  });

  async load(): Promise<void> {
    this._loading.set(true);
    try {
      this._tasks.set(await firstValueFrom(this.api.list()));
      this._loaded.set(true);
      this._error.set(null);
    } catch (error) {
      if (!isUnauthorized(error)) this._error.set('error.load');
    } finally {
      this._loading.set(false);
    }
  }

  /** Creates a task; resolves to true when it was saved. */
  async create(task: NewTask): Promise<boolean> {
    try {
      const created = await firstValueFrom(this.api.create(task));
      this._tasks.update(tasks => [created, ...tasks]);
      this.log({ key: 'log.added', title: created.title, assignee: created.assignee });
      this._error.set(null);
      return true;
    } catch (error) {
      if (!isUnauthorized(error)) this._error.set('error.save');
      return false;
    }
  }

  /** Moves a task to its next status. Ignored while that task is already updating. */
  async advance(task: TaskItem): Promise<void> {
    if (this._updating().has(task.id)) return;
    this.setUpdating(task.id, true);
    try {
      const updated = await firstValueFrom(this.api.setStatus(task.id, nextStatus(task.status)));
      this._tasks.update(tasks => tasks.map(item => (item.id === updated.id ? updated : item)));
      this.log({ key: 'log.moved', title: updated.title, status: updated.status });
      this._error.set(null);
    } catch (error) {
      if (!isUnauthorized(error)) this._error.set('error.status');
    } finally {
      this.setUpdating(task.id, false);
    }
  }

  /** Deletes a task; resolves to true when it was removed. */
  async remove(task: TaskItem): Promise<boolean> {
    try {
      await firstValueFrom(this.api.delete(task.id));
      this._tasks.update(tasks => tasks.filter(item => item.id !== task.id));
      this.log({ key: 'log.removed', title: task.title });
      this._error.set(null);
      return true;
    } catch (error) {
      if (!isUnauthorized(error)) this._error.set('error.delete');
      return false;
    }
  }

  clearError(): void {
    this._error.set(null);
  }

  /** Forgets everything (used on sign-out so the next user starts clean). */
  reset(): void {
    this._tasks.set([]);
    this._loaded.set(false);
    this._activity.set([]);
    this._error.set(null);
    this._updating.set(new Set());
    this.query.set('');
    this.filter.set('ALL');
  }

  private setUpdating(id: string, busy: boolean): void {
    this._updating.update(current => {
      const next = new Set(current);
      if (busy) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  private log(entry: Omit<ActivityEntry, 'id' | 'at'>): void {
    this._activity.update(entries => [{ ...entry, id: ++this.activityId, at: new Date() }, ...entries].slice(0, MAX_ACTIVITY));
  }
}

/** 401s are handled centrally by the auth interceptor (sign-out and redirect), so stores stay quiet. */
function isUnauthorized(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 401;
}
