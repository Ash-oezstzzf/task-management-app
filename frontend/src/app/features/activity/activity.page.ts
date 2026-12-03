import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { TaskStore } from '../../core/tasks/task.store';
import { UiStateService } from '../../core/ui/ui-state.service';

@Component({
  selector: 'app-activity-page',
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="activity-page">
      <div class="page-heading">
        <div>
          <p class="eyebrow">TEAM WORKSPACE <span aria-hidden="true">•</span> SESSION LOG</p>
          <h1>Team activity.</h1>
          <p class="subtitle">Changes made to the board during this session.</p>
        </div>
        <button class="primary" type="button" (click)="ui.openTaskForm()">＋ New task</button>
      </div>
      <section class="activity-panel" aria-labelledby="activity-heading">
        <div class="activity-head">
          <span class="activity-symbol" aria-hidden="true">◷</span>
          <div>
            <b id="activity-heading">Recent changes</b>
            <small>{{ store.activity().length }} action{{ store.activity().length === 1 ? '' : 's' }} this session</small>
          </div>
        </div>
        <ol class="activity-list">
          @for (entry of store.activity(); track entry.id) {
            <li class="activity-entry">
              <span class="activity-line" aria-hidden="true"></span>
              <div>
                <p>{{ entry.message }}</p>
                <time [attr.datetime]="entry.at.toISOString()">{{ entry.at | date: 'shortTime' }}</time>
              </div>
            </li>
          }
        </ol>
        @if (store.activity().length === 0) {
          <div class="activity-empty">
            <span aria-hidden="true">◷</span>
            <h2>No activity yet</h2>
            <p>When someone adds, moves, or removes a task, the change will appear here.</p>
            <button class="primary" type="button" (click)="ui.openTaskForm()">Add the first task</button>
          </div>
        }
      </section>
    </section>
  `
})
export class ActivityPage {
  protected readonly store = inject(TaskStore);
  protected readonly ui = inject(UiStateService);
}
