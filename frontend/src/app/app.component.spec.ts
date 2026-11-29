import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AppComponent } from './app.component';
import { TaskItem } from './task.model';

describe('AppComponent', () => {
  let fixture: ComponentFixture<AppComponent>;
  let component: AppComponent;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AppComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
    http.expectOne('/api/tasks').flush([]);
  });

  afterEach(() => http.verify());

  it('counts tasks and filters by status and search query', () => {
    const tasks: TaskItem[] = [
      { id: 1, title: 'Prepare release', description: null, assignee: 'Sample User', status: 'TODO', priority: 'HIGH', dueDate: null },
      { id: 2, title: 'Review launch', description: null, assignee: 'Demo Teammate', status: 'IN_PROGRESS', priority: 'MEDIUM', dueDate: null },
      { id: 3, title: 'Write notes', description: null, assignee: 'Sample User', status: 'DONE', priority: 'LOW', dueDate: null }
    ];
    component.tasks = tasks;
    component.query = 'sample';
    component.filter = 'TODO';
    expect(component.openCount).toBe(2);
    expect(component.inProgressCount).toBe(1);
    expect(component.doneCount).toBe(1);
    expect(component.visibleTasks.map(task => task.id)).toEqual([1]);
  });
});
