import { CommonModule } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TaskItem, TaskPriority, TaskStatus } from './task.model';
import { TaskService } from './task.service';

@Component({
  selector: 'app-root', standalone: true, imports: [CommonModule, FormsModule],
  template: `
    <div class="shell">
      <aside class="rail"><div class="brand-mark">t</div><span class="rail-icon active">▦</span><span class="rail-icon">◷</span><span class="rail-icon">⚙</span><div class="rail-bottom">S</div></aside>
      <main>
        <header><div><p class="eyebrow">WORKSPACE / OVERVIEW</p><h1>Good morning, team <span>✦</span></h1><p class="subtitle">Here’s what’s moving across your projects today.</p></div><button class="primary" (click)="showForm = !showForm">＋ New task</button></header>
        <section class="stats">
          <article><div class="stat-label">Open tasks <i>↗</i></div><strong>{{ openCount }}</strong><small>Across all priorities</small></article>
          <article><div class="stat-label">In progress <i>◷</i></div><strong>{{ inProgressCount }}</strong><small>Currently being worked on</small></article>
          <article><div class="stat-label">Completed <i>✓</i></div><strong>{{ doneCount }}</strong><small>Great work this week</small></article>
        </section>
        <section class="panel" *ngIf="showForm">
          <div class="panel-head"><div><p class="eyebrow">QUICK ADD</p><h2>Create a task</h2></div><button class="quiet" (click)="showForm = false">✕</button></div>
          <form (ngSubmit)="createTask()"><label>Task title<input name="title" [(ngModel)]="draft.title" required maxlength="140" placeholder="e.g. Review launch checklist"></label><label>Assignee<input name="assignee" [(ngModel)]="draft.assignee" required maxlength="100" placeholder="Team member"></label><label>Priority<select name="priority" [(ngModel)]="draft.priority"><option value="LOW">Low</option><option value="MEDIUM">Medium</option><option value="HIGH">High</option></select></label><label>Due date<input type="date" name="dueDate" [(ngModel)]="draft.dueDate"></label><button class="primary" [disabled]="saving">{{ saving ? 'Saving…' : 'Add task' }}</button></form>
        </section>
        <section class="panel">
          <div class="panel-head"><div><p class="eyebrow">YOUR TEAM</p><h2>Task board <span class="count">{{ visibleTasks.length }}</span></h2></div><div class="filters"><input aria-label="Search tasks" placeholder="⌕  Search tasks" [(ngModel)]="query"><select aria-label="Filter tasks" [(ngModel)]="filter"><option value="ALL">All statuses</option><option value="TODO">To do</option><option value="IN_PROGRESS">In progress</option><option value="DONE">Done</option></select></div></div>
          <div *ngIf="error" class="error">{{ error }}</div>
          <div class="task-table" *ngIf="visibleTasks.length; else empty"><div class="table-head"><span>TASK</span><span>ASSIGNEE</span><span>PRIORITY</span><span>STATUS</span><span>DUE DATE</span><span></span></div>
            <div class="task-row" *ngFor="let task of visibleTasks"><div class="task-title"><span class="check" [class.checked]="task.status === 'DONE'" (click)="cycle(task)" (keydown.enter)="cycle(task)" (keydown.space)="$event.preventDefault(); cycle(task)" role="button" tabindex="0" [attr.aria-label]="'Change status for ' + task.title">{{ task.status === 'DONE' ? '✓' : '' }}</span><div><b>{{ task.title }}</b><small>{{ task.description || 'No description' }}</small></div></div><span class="assignee"><i>{{ initials(task.assignee) }}</i>{{ task.assignee }}</span><span><em class="priority" [class]="'priority ' + task.priority.toLowerCase()">{{ title(task.priority) }}</em></span><span><button class="status" [class]="'status ' + task.status.toLowerCase()" (click)="cycle(task)">{{ title(task.status) }}⌄</button></span><span class="due">{{ task.dueDate || '—' }}</span><button class="remove" (click)="remove(task)" aria-label="Delete task">×</button></div>
          </div><ng-template #empty><div class="empty"><div>✦</div><h3>No tasks match this view</h3><p>Add a task or try changing your search.</p></div></ng-template>
        </section>
        <footer><span>Taskflow</span><span>Small steps, strong teams.</span></footer>
      </main>
    </div>`
})
export class AppComponent implements OnInit {
  private readonly tasksApi = inject(TaskService);
  tasks: TaskItem[] = [];
  query = '';
  filter: 'ALL' | TaskStatus = 'ALL';
  error = '';
  showForm = false;
  saving = false;
  draft = { title: '', assignee: '', priority: 'MEDIUM' as TaskPriority, dueDate: '' };
  ngOnInit(): void { this.load(); }
  get visibleTasks(): TaskItem[] {
    const q = this.query.trim().toLowerCase();
    return this.tasks.filter(t => (this.filter === 'ALL' || t.status === this.filter) &&
      (!q || `${t.title} ${t.assignee} ${t.description ?? ''}`.toLowerCase().includes(q)));
  }
  get openCount(): number { return this.tasks.filter(t => t.status !== 'DONE').length; }
  get inProgressCount(): number { return this.tasks.filter(t => t.status === 'IN_PROGRESS').length; }
  get doneCount(): number { return this.tasks.filter(t => t.status === 'DONE').length; }
  load(): void { this.tasksApi.list().subscribe({ next: items => { this.tasks = items; this.error = ''; }, error: () => this.error = 'Could not reach the task API. Start the backend and try again.' }); }
  createTask(): void {
    if (!this.draft.title.trim() || !this.draft.assignee.trim()) return;
    this.saving = true;
    this.tasksApi.create({ title: this.draft.title.trim(), description: null, assignee: this.draft.assignee.trim(), priority: this.draft.priority, status: 'TODO', dueDate: this.draft.dueDate || null })
      .subscribe({ next: () => { this.draft = { title: '', assignee: '', priority: 'MEDIUM', dueDate: '' }; this.showForm = false; this.saving = false; this.load(); }, error: () => { this.saving = false; this.error = 'Task could not be saved. Please retry.'; } });
  }
  cycle(task: TaskItem): void {
    const next: TaskStatus = task.status === 'TODO' ? 'IN_PROGRESS' : task.status === 'IN_PROGRESS' ? 'DONE' : 'TODO';
    this.tasksApi.setStatus(task.id, next).subscribe({ next: () => this.load(), error: () => this.error = 'Status could not be updated.' });
  }
  remove(task: TaskItem): void { this.tasksApi.delete(task.id).subscribe({ next: () => this.load(), error: () => this.error = 'Task could not be deleted.' }); }
  initials(name: string): string { return name.split(/\s+/).map(part => part[0]).slice(0, 2).join('').toUpperCase(); }
  title(value: string): string { return value.toLowerCase().replace('_', ' ').replace(/\b\w/g, c => c.toUpperCase()); }
}
