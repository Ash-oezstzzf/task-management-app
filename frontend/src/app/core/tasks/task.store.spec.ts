import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { TaskItem } from './task.model';
import { TaskStore } from './task.store';

const tasks: TaskItem[] = [
  { id: 't-1', title: 'Prepare release', description: 'Checklist', assignee: 'Sample User', status: 'TODO', priority: 'HIGH', dueDate: null, canEdit: true },
  { id: 't-2', title: 'Review launch', description: null, assignee: 'Demo Teammate', status: 'IN_PROGRESS', priority: 'MEDIUM', dueDate: null, canEdit: true },
  { id: 't-3', title: 'Write notes', description: null, assignee: 'Sample User', status: 'DONE', priority: 'LOW', dueDate: null, canEdit: true }
];

/** Lets the store's awaited HTTP call settle after a flush. */
const settle = () => new Promise(resolve => setTimeout(resolve));

describe('TaskStore', () => {
  let store: TaskStore;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({ providers: [provideZonelessChangeDetection(), provideHttpClient(), provideHttpClientTesting()] });
    store = TestBed.inject(TaskStore);
    http = TestBed.inject(HttpTestingController);
    const loading = store.load();
    http.expectOne('/api/tasks').flush(tasks);
    await loading;
  });

  afterEach(() => http.verify());

  it('derives counts and board columns from the loaded tasks', () => {
    expect(store.openCount()).toBe(2);
    expect(store.inProgressCount()).toBe(1);
    expect(store.doneCount()).toBe(1);
    expect(store.columns().TODO.map(t => t.id)).toEqual(['t-1']);
    expect(store.loading()).toBe(false);
  });

  it('filters by status and by text in title, assignee or description', () => {
    store.query.set('sample');
    expect(store.visibleTasks().map(t => t.id)).toEqual(['t-1', 't-3']);
    store.filter.set('DONE');
    expect(store.visibleTasks().map(t => t.id)).toEqual(['t-3']);
    store.filter.set('ALL');
    store.query.set('CHECKLIST');
    expect(store.visibleTasks().map(t => t.id)).toEqual(['t-1']);
  });

  it('adds a created task to the top and logs the activity', async () => {
    const saving = store.create({ title: 'New', description: null, assignee: 'Ada', status: 'TODO', priority: 'LOW', dueDate: null });
    const req = http.expectOne('/api/tasks');
    expect(req.request.method).toBe('POST');
    req.flush({ id: 't-4', title: 'New', description: null, assignee: 'Ada', status: 'TODO', priority: 'LOW', dueDate: null, canEdit: true });
    expect(await saving).toBe(true);
    expect(store.tasks()[0].id).toBe('t-4');
    expect(store.activity()[0]).toMatchObject({ key: 'log.added', title: 'New', assignee: 'Ada' });
  });

  it('marks a task as updating while its status changes, then applies the result', async () => {
    const moving = store.advance(tasks[0]);
    expect(store.updating().has('t-1')).toBe(true);
    void store.advance(tasks[0]); // ignored: already updating
    const req = http.expectOne('/api/tasks/t-1/status');
    expect(req.request.body).toEqual({ status: 'IN_PROGRESS' });
    req.flush({ ...tasks[0], status: 'IN_PROGRESS' });
    await moving;
    expect(store.updating().has('t-1')).toBe(false);
    expect(store.inProgressCount()).toBe(2);
  });

  it('keeps the task and shows an error when deleting fails', async () => {
    const removing = store.remove(tasks[1]);
    http.expectOne('/api/tasks/t-2').flush({ error: 'boom' }, { status: 500, statusText: 'Server Error' });
    expect(await removing).toBe(false);
    expect(store.tasks().length).toBe(3);
    expect(store.error()).toBe('error.delete');
  });

  it('stays quiet on 401 because the interceptor handles sign-out', async () => {
    const loading = store.load();
    http.expectOne('/api/tasks').flush({}, { status: 401, statusText: 'Unauthorized' });
    await loading;
    await settle();
    expect(store.error()).toBeNull();
  });

  it('counts as loaded only after a successful load, and keeps the board when a reload fails', async () => {
    expect(store.loaded()).toBe(true);
    const reload = store.load();
    http.expectOne('/api/tasks').flush('down', { status: 500, statusText: 'Server Error' });
    await reload;
    expect(store.error()).toBe('error.load');
    expect(store.loaded()).toBe(true);
    expect(store.tasks().length).toBe(3);
    store.reset();
    expect(store.loaded()).toBe(false);
  });

  it('forgets everything on reset', () => {
    store.query.set('x');
    store.reset();
    expect(store.tasks()).toEqual([]);
    expect(store.query()).toBe('');
    expect(store.activity()).toEqual([]);
  });
});
