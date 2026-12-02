import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AppComponent } from './app.component';
import { TaskItem } from './task.model';

const TOKEN_KEY = 'task-token';

function setup() {
  TestBed.configureTestingModule({
    imports: [AppComponent],
    providers: [provideHttpClient(), provideHttpClientTesting()]
  });
  const http = TestBed.inject(HttpTestingController);
  const fixture: ComponentFixture<AppComponent> = TestBed.createComponent(AppComponent);
  return { http, fixture, component: fixture.componentInstance };
}

describe('AppComponent (signed in)', () => {
  let component: AppComponent;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.setItem(TOKEN_KEY, 'test-token');
    const s = setup();
    component = s.component;
    http = s.http;
    s.fixture.detectChanges();
    const request = http.expectOne('/api/tasks');
    expect(request.request.headers.get('Authorization')).toBe('Bearer test-token');
    request.flush([]);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('counts tasks and filters by status and search query', () => {
    const tasks: TaskItem[] = [
      { id: '3b0f8a52-1c4e-4d7a-9e21-5f6a7b8c9d01', title: 'Prepare release', description: null, assignee: 'Sample User', status: 'TODO', priority: 'HIGH', dueDate: null },
      { id: '7d2e4f60-8a1b-4c3d-9e5f-0a1b2c3d4e02', title: 'Review launch', description: null, assignee: 'Demo Teammate', status: 'IN_PROGRESS', priority: 'MEDIUM', dueDate: null },
      { id: 'a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c03', title: 'Write notes', description: null, assignee: 'Sample User', status: 'DONE', priority: 'LOW', dueDate: null }
    ];
    component.tasks = tasks;
    component.query = 'sample';
    component.filter = 'TODO';
    expect(component.openCount).toBe(2);
    expect(component.inProgressCount).toBe(1);
    expect(component.doneCount).toBe(1);
    expect(component.visibleTasks.map(task => task.id)).toEqual(['3b0f8a52-1c4e-4d7a-9e21-5f6a7b8c9d01']);
  });
});

describe('AppComponent (signed out)', () => {
  afterEach(() => sessionStorage.clear());

  it('shows sign-in instead of calling the API', () => {
    sessionStorage.removeItem(TOKEN_KEY);
    const { http, fixture, component } = setup();
    fixture.detectChanges();
    expect(component.isAuthenticated).toBe(false);
    http.expectNone('/api/tasks');
    http.verify();
  });
});
