import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { I18nService } from '../../core/i18n/i18n.service';
import { initials, isOverdue, nextStatus } from '../../core/tasks/task-labels';
import { TaskItem } from '../../core/tasks/task.model';

/** One task on the board. Presentational: it only emits what the user asked for. */
@Component({
  selector: 'app-task-card',
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './task-card.component.html',
  host: { class: 'task-card', role: 'listitem' }
})
export class TaskCardComponent {
  protected readonly i18n = inject(I18nService);

  readonly task = input.required<TaskItem>();
  readonly updating = input(false);

  readonly advance = output<TaskItem>();
  readonly remove = output<TaskItem>();

  protected readonly initials = computed(() => initials(this.task().assignee));
  protected readonly overdue = computed(() => isOverdue(this.task()));
  protected readonly nextLabel = computed(() => this.i18n.status(nextStatus(this.task().status)));
  protected readonly actionText = computed(() => {
    if (this.updating()) return this.i18n.t('card.updating');
    return this.task().status === 'DONE' ? this.i18n.t('card.reopen') : this.i18n.t('card.moveTo', { status: this.nextLabel() });
  });
}
