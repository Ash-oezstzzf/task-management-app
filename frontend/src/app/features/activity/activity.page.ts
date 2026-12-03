import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { I18nService } from '../../core/i18n/i18n.service';
import { ActivityEntry, TaskStore } from '../../core/tasks/task.store';
import { UiStateService } from '../../core/ui/ui-state.service';

@Component({
  selector: 'app-activity-page',
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="activity-page">
      <div class="page-heading">
        <div>
          <p class="eyebrow">{{ i18n.t('board.eyebrow') }} <span aria-hidden="true">•</span> {{ i18n.t('activity.eyebrow') }}</p>
          <h1>{{ i18n.t('activity.heading') }}</h1>
          <p class="subtitle">{{ i18n.t('activity.subtitle') }}</p>
        </div>
        <button class="primary" type="button" (click)="ui.openTaskForm()"><span aria-hidden="true">＋</span> {{ i18n.t('nav.newTask') }}</button>
      </div>
      <section class="activity-panel" aria-labelledby="activity-heading">
        <div class="activity-head">
          <span class="activity-symbol" aria-hidden="true">◷</span>
          <div>
            <h2 id="activity-heading" class="activity-title">{{ i18n.t('activity.recent') }}</h2>
            <small>{{ i18n.plural('activity.count', store.activity().length) }}</small>
          </div>
        </div>
        @if (store.activity().length) {
          <ol class="activity-list">
            @for (entry of store.activity(); track entry.id) {
              <li class="activity-entry">
                <span class="activity-line" aria-hidden="true"></span>
                <div>
                  <p>{{ describe(entry) }}</p>
                  <time [attr.datetime]="entry.at.toISOString()">{{ entry.at | date: 'shortTime' : undefined : i18n.locale() }}</time>
                </div>
              </li>
            }
          </ol>
        } @else {
          <div class="activity-empty">
            <span aria-hidden="true">◷</span>
            <h3>{{ i18n.t('activity.emptyTitle') }}</h3>
            <p>{{ i18n.t('activity.emptyText') }}</p>
            <button class="primary" type="button" (click)="ui.openTaskForm()">{{ i18n.t('activity.emptyAction') }}</button>
          </div>
        }
      </section>
    </section>
  `
})
export class ActivityPage {
  protected readonly store = inject(TaskStore);
  protected readonly ui = inject(UiStateService);
  protected readonly i18n = inject(I18nService);

  protected describe(entry: ActivityEntry): string {
    return this.i18n.t(entry.key, {
      title: entry.title,
      assignee: entry.assignee ?? '',
      status: entry.status ? this.i18n.status(entry.status) : ''
    });
  }
}
