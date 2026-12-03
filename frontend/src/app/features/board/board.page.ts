import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { label } from '../../core/tasks/task-labels';
import { StatusFilter, TASK_STATUSES, TaskItem } from '../../core/tasks/task.model';
import { TaskStore } from '../../core/tasks/task.store';
import { UiStateService } from '../../core/ui/ui-state.service';
import { DialogFocusDirective } from '../../shared/dialog-focus.directive';
import { TaskCardComponent } from './task-card.component';

@Component({
  selector: 'app-board-page',
  imports: [TaskCardComponent, DialogFocusDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './board.page.html'
})
export class BoardPage {
  protected readonly store = inject(TaskStore);
  protected readonly ui = inject(UiStateService);
  protected readonly statuses = TASK_STATUSES;
  protected readonly label = label;

  /** The task waiting for delete confirmation. */
  protected readonly pendingDelete = signal<TaskItem | null>(null);
  protected readonly deleting = signal(false);

  protected setFilter(value: string): void {
    this.store.filter.set(value as StatusFilter);
  }

  protected async confirmDelete(): Promise<void> {
    const task = this.pendingDelete();
    if (!task || this.deleting()) return;
    this.deleting.set(true);
    await this.store.remove(task);
    this.deleting.set(false);
    this.pendingDelete.set(null);
  }
}
