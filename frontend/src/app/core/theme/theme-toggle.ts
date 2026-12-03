import { DOCUMENT } from '@angular/common';
import { ChangeDetectionStrategy, Component, Injectable, effect, inject, signal } from '@angular/core';
import { I18nService } from '../i18n/i18n.service';

export type Theme = 'light' | 'dark';

/**
 * Light/dark theme. public/theme-init.js sets data-theme before the first paint (saved choice,
 * else the system setting); this service starts from that and saves later changes.
 */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly document = inject(DOCUMENT);
  readonly theme = signal<Theme>(this.document.documentElement.dataset['theme'] === 'dark' ? 'dark' : 'light');

  constructor() {
    effect(() => {
      const theme = this.theme();
      this.document.documentElement.dataset['theme'] = theme;
      this.document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme === 'dark' ? '#111a31' : '#f4f6f8');
    });
  }

  toggle(): void {
    this.theme.update(theme => (theme === 'dark' ? 'light' : 'dark'));
    try {
      localStorage.setItem('theme', this.theme());
    } catch {
      // Storage unavailable: the choice lasts for this visit.
    }
  }
}

@Component({
  selector: 'app-theme-toggle',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button type="button" class="theme-toggle" (click)="theme.toggle()"
      [attr.aria-label]="i18n.t(theme.theme() === 'dark' ? 'theme.toLight' : 'theme.toDark')">
      @if (theme.theme() === 'dark') {
        <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="4.5" /><path d="M12 2v2.5M12 19.5V22M2 12h2.5M19.5 12H22M4.9 4.9l1.8 1.8M17.3 17.3l1.8 1.8M4.9 19.1l1.8-1.8M17.3 6.7l1.8-1.8" /></svg>
      } @else {
        <svg viewBox="0 0 24 24" aria-hidden="true"><path class="fill" d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z" /></svg>
      }
    </button>
  `
})
export class ThemeToggle {
  protected readonly theme = inject(ThemeService);
  protected readonly i18n = inject(I18nService);
}
