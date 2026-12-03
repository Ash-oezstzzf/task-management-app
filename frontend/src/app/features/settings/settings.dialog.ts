import { ChangeDetectionStrategy, Component, inject, output } from '@angular/core';
import { UiStateService } from '../../core/ui/ui-state.service';
import { DialogFocusDirective } from '../../shared/dialog-focus.directive';

@Component({
  selector: 'app-settings-dialog',
  imports: [DialogFocusDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-backdrop" (click)="closed.emit()">
      <section
        class="dialog settings-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="settings-title"
        appDialogFocus
        (escape)="closed.emit()"
        (click)="$event.stopPropagation()">
        <div class="dialog-head">
          <div>
            <p class="eyebrow">PREFERENCES</p>
            <h2 id="settings-title">Board settings</h2>
          </div>
          <button type="button" class="close" aria-label="Close settings" (click)="closed.emit()">×</button>
        </div>
        <p class="settings-copy">Adjust how much detail fits on the board.</p>
        <button
          type="button"
          class="density-toggle"
          role="switch"
          [attr.aria-checked]="ui.compactCards()"
          (click)="ui.compactCards.update(on => !on)">
          <span><b>Compact cards</b><small>Reduce vertical spacing between tasks.</small></span>
          <span class="switch-track" [class.on]="ui.compactCards()"><i></i></span>
        </button>
        <div class="dialog-actions">
          <button type="button" class="primary" (click)="closed.emit()">Done</button>
        </div>
      </section>
    </div>
  `
})
export class SettingsDialog {
  protected readonly ui = inject(UiStateService);
  readonly closed = output<void>();
}
