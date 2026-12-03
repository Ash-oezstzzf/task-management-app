import { ChangeDetectionStrategy, Component, booleanAttribute, inject, input } from '@angular/core';
import { I18nService, LANGUAGES } from './i18n.service';

/**
 * A native select for the interface language: keyboard and screen-reader friendly without extra code.
 * Each option is marked with its own language so screen readers pronounce "Français" or "हिन्दी" correctly.
 */
@Component({
  selector: 'app-language-picker',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <label class="lang-picker">
      <span class="sr-only">{{ i18n.t('nav.language') }}</span>
      <select class="lang-toggle" [class.lang-toggle-light]="light()" (change)="i18n.use($any($event.target).value)">
        @for (language of languages; track language.code) {
          <option [value]="language.code" [attr.lang]="language.code" [selected]="language.code === i18n.lang()">{{ language.name }}</option>
        }
      </select>
    </label>
  `
})
export class LanguagePicker {
  protected readonly i18n = inject(I18nService);
  protected readonly languages = LANGUAGES;
  /** Styling for light backgrounds (the sign-in card). */
  readonly light = input(false, { transform: booleanAttribute });
}
