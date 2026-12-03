import { ChangeDetectionStrategy, Component, inject, output } from '@angular/core';
import { I18nService, LANGUAGES, Lang } from '../../core/i18n/i18n.service';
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
            <p class="eyebrow">{{ i18n.t('settings.eyebrow') }}</p>
            <h2 id="settings-title">{{ i18n.t('settings.heading') }}</h2>
          </div>
          <button type="button" class="close" [attr.aria-label]="i18n.t('settings.close')" (click)="closed.emit()">×</button>
        </div>
        <p class="settings-copy">{{ i18n.t('settings.copy') }}</p>
        <button
          type="button"
          class="density-toggle"
          role="switch"
          [attr.aria-checked]="ui.compactCards()"
          (click)="ui.compactCards.update(on => !on)">
          <span><b>{{ i18n.t('settings.compact') }}</b><small>{{ i18n.t('settings.compactHint') }}</small></span>
          <span class="switch-track" [class.on]="ui.compactCards()"><i></i></span>
        </button>
        <label class="language-setting">
          {{ i18n.t('settings.language') }}
          <select [value]="i18n.lang()" (change)="setLanguage($any($event.target).value)">
            @for (language of languages; track language.code) {
              <option [value]="language.code" [attr.lang]="language.code">{{ language.name }}</option>
            }
          </select>
        </label>
        <div class="dialog-actions">
          <button type="button" class="primary" (click)="closed.emit()">{{ i18n.t('settings.done') }}</button>
        </div>
      </section>
    </div>
  `
})
export class SettingsDialog {
  protected readonly ui = inject(UiStateService);
  protected readonly i18n = inject(I18nService);
  protected readonly languages = LANGUAGES;
  readonly closed = output<void>();

  protected setLanguage(code: string): void {
    if (code === 'en' || code === 'de') this.i18n.lang.set(code satisfies Lang);
  }
}
