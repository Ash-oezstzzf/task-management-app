import { Injectable, signal } from '@angular/core';

/** UI state shared across pages: which dialog is open and the board density. */
@Injectable({ providedIn: 'root' })
export class UiStateService {
  readonly taskFormOpen = signal(false);
  readonly settingsOpen = signal(false);
  readonly compactCards = signal(false);

  openTaskForm(): void {
    this.taskFormOpen.set(true);
  }

  closeAll(): void {
    this.taskFormOpen.set(false);
    this.settingsOpen.set(false);
  }
}
