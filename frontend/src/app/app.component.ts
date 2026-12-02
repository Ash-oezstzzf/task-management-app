import { CommonModule } from '@angular/common';
import { ChangeDetectorRef, Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { NewTask, TaskItem, TaskPriority, TaskStatus } from './task.model';
import { TaskService } from './task.service';

type TaskView = 'board' | 'activity';
interface ActivityEntry { id: number; message: string; time: string; }

@Component({
  selector: 'app-root', standalone: true, imports: [CommonModule, FormsModule],
  template: `
    <div class="shell" [class.compact]="compactMode">
      <section class="auth-screen" *ngIf="!isAuthenticated"><form class="auth-card" #authForm="ngForm" (ngSubmit)="submitAuth()"><p class="eyebrow">TASKFLOW</p><h1>{{ authRegister ? 'Create your account' : 'Welcome back' }}</h1><label>Email<input name="authEmail" type="email" [(ngModel)]="authEmail" required maxlength="254" autocomplete="email"></label><label>Password<input name="authPassword" type="password" [(ngModel)]="authPassword" required minlength="12" maxlength="72" [attr.autocomplete]="authRegister ? 'new-password' : 'current-password'"></label><small class="auth-hint" *ngIf="authRegister" style="display:block;margin-top:-6px;color:#6b7280;font-size:12px">Use 12 to 72 characters.</small><p class="error" role="alert" *ngIf="authError">{{ authError }}</p><button class="primary" type="submit" [disabled]="authBusy || authForm.invalid">{{ authBusy ? 'Please wait…' : (authRegister ? 'Register' : 'Sign in') }}</button><button class="auth-switch" type="button" (click)="authRegister = !authRegister; authError = ''">{{ authRegister ? 'Already registered? Sign in' : 'Create an account' }}</button></form></section>
      <header class="topbar">
        <a class="brand" href="#board" (click)="$event.preventDefault(); setView('board')"><span class="brand-mark">t</span><span>task<span>flow</span></span></a>
        <nav class="main-nav" aria-label="Taskflow workspace">
          <button type="button" [class.active]="activeView === 'board'" [attr.aria-current]="activeView === 'board' ? 'page' : null" (click)="setView('board')"><span aria-hidden="true">▦</span> Board</button>
          <button type="button" [class.active]="activeView === 'activity'" [attr.aria-current]="activeView === 'activity' ? 'page' : null" (click)="setView('activity')"><span aria-hidden="true">◷</span> Activity <span class="activity-count" *ngIf="activity.length">{{ activity.length }}</span></button>
          <button type="button" class="nav-settings" aria-label="Board settings" (click)="settingsOpen = true"><span aria-hidden="true">⚙</span><span class="settings-label">Settings</span></button>
        </nav>
        <button class="nav-settings" type="button" (click)="logout()">Sign out</button>
        <button class="primary new-task" type="button" (click)="openCreate()"><span aria-hidden="true">＋</span> New task</button>
      </header>

      <main>
        <ng-container [ngSwitch]="activeView">
          <section *ngSwitchCase="'board'" id="board">
            <div class="page-heading"><div><p class="eyebrow">TEAM WORKSPACE <span>•</span> OVERVIEW</p><h1>Make progress visible.</h1><p class="subtitle">A shared place to plan the work and keep it moving.</p></div><div class="date-stamp"><span class="date-dot"></span> Live task board</div></div>
            <section class="stats" aria-label="Task summary"><article class="stat-open"><span class="stat-icon">↗</span><div><small>Open tasks</small><strong>{{ openCount }}</strong></div><span class="stat-note">Ready to pick up</span></article><article class="stat-progress"><span class="stat-icon">◷</span><div><small>In progress</small><strong>{{ inProgressCount }}</strong></div><span class="stat-note">Moving forward</span></article><article class="stat-done"><span class="stat-icon">✓</span><div><small>Completed</small><strong>{{ doneCount }}</strong></div><span class="stat-note">Work delivered</span></article></section>

            <section class="board-panel">
              <div class="board-toolbar"><div><p class="eyebrow">YOUR TEAM</p><h2>Task board <span class="total-count">{{ visibleTasks.length }}</span></h2></div><div class="filters"><label class="search"><span aria-hidden="true">⌕</span><input aria-label="Search tasks" placeholder="Search tasks or assignees" [(ngModel)]="query"></label><label class="status-filter"><span class="sr-only">Filter tasks by status</span><select aria-label="Filter tasks" [(ngModel)]="filter"><option value="ALL">All statuses</option><option value="TODO">To do</option><option value="IN_PROGRESS">In progress</option><option value="DONE">Done</option></select></label><button class="refresh" type="button" aria-label="Refresh tasks" (click)="load()">↻</button></div></div>
              <p *ngIf="error" class="error" role="alert">{{ error }}</p>
              <div class="board-columns">
                <section class="lane" [ngClass]="'lane-' + status.toLowerCase()" *ngFor="let status of statuses" [attr.aria-label]="title(status) + ' tasks'">
                  <div class="lane-heading"><div><span class="lane-marker"></span><h3>{{ title(status) }}</h3></div><span class="lane-count">{{ tasksFor(status).length }}</span></div>
                  <article class="task-card" *ngFor="let task of tasksFor(status)">
                    <div class="card-top"><span class="priority" [ngClass]="'priority-' + task.priority.toLowerCase()"><i></i>{{ title(task.priority) }} priority</span><button type="button" class="remove" [attr.aria-label]="'Delete ' + task.title" (click)="requestRemove(task)">×</button></div>
                    <h4>{{ task.title }}</h4><p class="task-description">{{ task.description || 'No details added yet.' }}</p>
                    <div class="card-meta"><span class="assignee"><i>{{ initials(task.assignee) }}</i>{{ task.assignee }}</span><span class="due" [class.overdue]="isOverdue(task)">{{ task.dueDate ? (task.dueDate | date:'MMM d':'UTC') : 'No due date' }}</span></div>
                    <button type="button" class="advance" [ngClass]="'advance-' + task.status.toLowerCase()" [disabled]="updatingTasks.has(task.id)" [attr.aria-label]="'Move ' + task.title + ' to ' + title(nextStatus(task.status))" (click)="cycle(task)">{{ updatingTasks.has(task.id) ? 'Updating…' : task.status === 'DONE' ? 'Reopen task' : 'Move to ' + title(nextStatus(task.status)) }} <span aria-hidden="true">{{ task.status === 'DONE' ? '↺' : '→' }}</span></button>
                  </article>
                  <p class="lane-empty" *ngIf="tasksFor(status).length === 0">Nothing here right now.</p>
                </section>
              </div>
              <div class="empty-board" *ngIf="!visibleTasks.length"><span aria-hidden="true">✳</span><b>No tasks match these filters</b><p>Try another search, or create a task for the team.</p><button class="primary" type="button" (click)="openCreate()">Create a task</button></div>
            </section>
          </section>

          <section *ngSwitchCase="'activity'" class="activity-page"><div class="page-heading"><div><p class="eyebrow">TEAM WORKSPACE <span>•</span> SESSION LOG</p><h1>Team activity.</h1><p class="subtitle">Changes made to the board during this session.</p></div><button class="primary" type="button" (click)="openCreate()">＋ New task</button></div><section class="activity-panel"><div class="activity-head"><span class="activity-symbol">◷</span><div><b>Recent changes</b><small>{{ activity.length }} action{{ activity.length === 1 ? '' : 's' }} this session</small></div></div><article class="activity-entry" *ngFor="let entry of activity"><span class="activity-line"></span><div><p>{{ entry.message }}</p><time>{{ entry.time }}</time></div></article><div class="activity-empty" *ngIf="!activity.length"><span>◷</span><h2>No activity yet</h2><p>When someone adds, moves, or removes a task, the change will appear here.</p><button class="primary" type="button" (click)="openCreate()">Add the first task</button></div></section></section>
        </ng-container>
        <footer><span>Taskflow <i>•</i> Team workspace</span><span>Keep work moving, together.</span></footer>
      </main>

      <div class="modal-backdrop" *ngIf="showForm" (click)="closeForm()"><section class="dialog" role="dialog" aria-modal="true" aria-labelledby="create-title" (click)="$event.stopPropagation()"><div class="dialog-head"><div><p class="eyebrow">QUICK ADD</p><h2 id="create-title">Create a task</h2></div><button type="button" class="close" aria-label="Close task form" (click)="closeForm()">×</button></div><form (ngSubmit)="createTask()"><label>Task title<input name="title" [(ngModel)]="draft.title" required maxlength="140" placeholder="e.g. Review launch checklist"></label><label>Details <span class="optional">Optional</span><textarea name="description" [(ngModel)]="draft.description" maxlength="500" rows="3" placeholder="Add context for the team"></textarea></label><label>Assignee<input name="assignee" [(ngModel)]="draft.assignee" required maxlength="100" placeholder="Team member"></label><div class="form-row"><label>Priority<select name="priority" [(ngModel)]="draft.priority"><option value="LOW">Low</option><option value="MEDIUM">Medium</option><option value="HIGH">High</option></select></label><label>Due date<input type="date" name="dueDate" [(ngModel)]="draft.dueDate"></label></div><p *ngIf="error" class="error" role="alert">{{ error }}</p><div class="dialog-actions"><button class="secondary" type="button" (click)="closeForm()">Cancel</button><button class="primary" type="submit" [disabled]="saving">{{ saving ? 'Saving…' : 'Add task' }}</button></div></form></section></div>
      <div class="modal-backdrop" *ngIf="settingsOpen" (click)="settingsOpen = false"><section class="dialog settings-dialog" role="dialog" aria-modal="true" aria-labelledby="settings-title" (click)="$event.stopPropagation()"><div class="dialog-head"><div><p class="eyebrow">PREFERENCES</p><h2 id="settings-title">Board settings</h2></div><button type="button" class="close" aria-label="Close settings" (click)="settingsOpen = false">×</button></div><p class="settings-copy">Adjust how much detail fits on the board.</p><button type="button" class="density-toggle" role="switch" [attr.aria-checked]="compactMode" (click)="compactMode = !compactMode"><span><b>Compact cards</b><small>Reduce vertical spacing between tasks.</small></span><span class="switch-track" [class.on]="compactMode"><i></i></span></button><div class="dialog-actions"><button type="button" class="primary" (click)="settingsOpen = false">Done</button></div></section></div>
      <div class="confirm-backdrop" *ngIf="pendingDelete" (click)="pendingDelete = null"><section class="confirm-dialog" role="alertdialog" aria-modal="true" aria-labelledby="delete-title" (click)="$event.stopPropagation()"><span class="delete-mark">!</span><h2 id="delete-title">Delete this task?</h2><p><b>{{ pendingDelete.title }}</b> will be removed from the board.</p><div><button class="secondary" type="button" [disabled]="deletingTask" (click)="pendingDelete = null">Keep task</button><button class="danger" type="button" [disabled]="deletingTask" (click)="remove()">{{ deletingTask ? 'Deleting…' : 'Delete task' }}</button></div></section></div>
    </div>`
})
export class AppComponent implements OnInit {
  private readonly tasksApi = inject(TaskService);
  /** Zoneless: HTTP callbacks must mark this view for re-rendering. */
  private readonly changes = inject(ChangeDetectorRef);
  tasks: TaskItem[] = [];
  query = '';
  filter: 'ALL' | TaskStatus = 'ALL';
  activeView: TaskView = 'board';
  statuses: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'DONE'];
  error = '';
  showForm = false;
  settingsOpen = false;
  compactMode = false;
  saving = false;
  updatingTasks = new Set<string>();
  deletingTask = false;
  pendingDelete: TaskItem | null = null;
  activity: ActivityEntry[] = [];
  private activityId = 0;
  draft = { title: '', description: '', assignee: '', priority: 'MEDIUM' as TaskPriority, dueDate: '' };

  isAuthenticated = !!sessionStorage.getItem('task-token');authRegister=false;authBusy=false;authEmail='';authPassword='';authError='';
  ngOnInit(): void { if (this.isAuthenticated) this.load(); }
  submitAuth(): void { this.authBusy=true;this.authError='';this.tasksApi.authenticate(this.authEmail.trim(),this.authPassword,this.authRegister).pipe(finalize(() => this.changes.markForCheck())).subscribe({next:r=>{sessionStorage.setItem('task-token',r.token);this.isAuthenticated=true;this.authPassword='';this.authBusy=false;this.load();},error:e=>{this.authError=e.status===429?'Too many attempts. Wait a minute and retry.':e.status===409?'An account already uses that email. Try signing in.':e.status===400?'Enter a valid email and a password of 12 to 72 characters.':'Could not authenticate. Check your email and password.';this.authBusy=false;}}); }
  logout(): void {sessionStorage.removeItem('task-token');this.isAuthenticated=false;this.tasks=[];}
  get visibleTasks(): TaskItem[] {
    const q = this.query.trim().toLowerCase();
    return this.tasks.filter(task => (this.filter === 'ALL' || task.status === this.filter) && (!q || `${task.title} ${task.assignee} ${task.description ?? ''}`.toLowerCase().includes(q)));
  }
  get openCount(): number { return this.tasks.filter(task => task.status !== 'DONE').length; }
  get inProgressCount(): number { return this.tasks.filter(task => task.status === 'IN_PROGRESS').length; }
  get doneCount(): number { return this.tasks.filter(task => task.status === 'DONE').length; }
  load(): void { this.tasksApi.list().pipe(finalize(() => this.changes.markForCheck())).subscribe({ next: items => { this.tasks = items; this.error = ''; }, error: e => { if(e.status===401){this.logout();this.authError='Your session expired. Sign in again.';}else this.error = 'Could not reach the task API. Start the backend and try again.'; } }); }
  setView(view: TaskView): void { this.activeView = view; }
  tasksFor(status: TaskStatus): TaskItem[] { return this.visibleTasks.filter(task => task.status === status); }
  nextStatus(status: TaskStatus): TaskStatus { return status === 'TODO' ? 'IN_PROGRESS' : status === 'IN_PROGRESS' ? 'DONE' : 'TODO'; }
  createTask(): void {
    const title = this.draft.title.trim(); const assignee = this.draft.assignee.trim();
    if (!title || !assignee) return;
    const task: NewTask = { title, description: this.draft.description.trim() || null, assignee, priority: this.draft.priority, status: 'TODO', dueDate: this.draft.dueDate || null };
    this.saving = true;
    this.tasksApi.create(task).pipe(finalize(() => this.changes.markForCheck())).subscribe({ next: created => { this.tasks = [created, ...this.tasks]; this.addActivity(`Added “${created.title}” for ${created.assignee}.`); this.draft = { title: '', description: '', assignee: '', priority: 'MEDIUM', dueDate: '' }; this.showForm = false; this.saving = false; this.error = ''; }, error: () => { this.saving = false; this.error = 'Task could not be saved. Please retry.'; } });
  }
  openCreate(): void { this.error = ''; this.showForm = true; }
  closeForm(): void { this.showForm = false; this.error = ''; }
  cycle(task: TaskItem): void {
    if (this.updatingTasks.has(task.id)) return;
    const status = this.nextStatus(task.status);
    this.updatingTasks.add(task.id);
    this.tasksApi.setStatus(task.id, status).pipe(finalize(() => this.changes.markForCheck())).subscribe({ next: updated => { this.tasks = this.tasks.map(item => item.id === updated.id ? updated : item); this.addActivity(`Moved “${updated.title}” to ${this.title(updated.status)}.`); this.error = ''; this.updatingTasks.delete(task.id); }, error: () => { this.error = 'Status could not be updated.'; this.updatingTasks.delete(task.id); } });
  }
  requestRemove(task: TaskItem): void { this.pendingDelete = task; }
  remove(): void {
    const task = this.pendingDelete; if (!task || this.deletingTask) return;
    this.deletingTask = true;
    this.tasksApi.delete(task.id).pipe(finalize(() => this.changes.markForCheck())).subscribe({ next: () => { this.tasks = this.tasks.filter(item => item.id !== task.id); this.pendingDelete = null; this.addActivity(`Removed “${task.title}” from the board.`); this.error = ''; this.deletingTask = false; }, error: () => { this.pendingDelete = null; this.error = 'Task could not be deleted.'; this.deletingTask = false; } });
  }
  isOverdue(task: TaskItem): boolean { return !!task.dueDate && task.status !== 'DONE' && task.dueDate < new Date().toISOString().slice(0, 10); }
  initials(name: string): string { return name.split(/\s+/).map(part => part[0]).slice(0, 2).join('').toUpperCase(); }
  title(value: string): string { return value.toLowerCase().replace('_', ' ').replace(/\b\w/g, character => character.toUpperCase()); }
  private addActivity(message: string): void { this.activity = [{ id: ++this.activityId, message, time: new Date().toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }) }, ...this.activity].slice(0, 20); }
}
