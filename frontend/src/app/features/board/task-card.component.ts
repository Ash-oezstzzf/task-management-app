import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { initials, isOverdue, label, nextStatus } from '../../core/tasks/task-labels';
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
  readonly task = input.required<TaskItem>();
  readonly updating = input(false);

  readonly advance = output<TaskItem>();
  readonly remove = output<TaskItem>();

  protected readonly priorityLabel = computed(() => `${label(this.task().priority)} priority`);
  protected readonly initials = computed(() => initials(this.task().assignee));
  protected readonly overdue = computed(() => isOverdue(this.task()));
  protected readonly nextLabel = computed(() => label(nextStatus(this.task().status)));
  protected readonly actionText = computed(() => {
    if (this.updating()) return 'Updating…';
    return this.task().status === 'DONE' ? 'Reopen task' : `Move to ${this.nextLabel()}`;
  });
}
