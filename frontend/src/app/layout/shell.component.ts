import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { I18nService } from '../core/i18n/i18n.service';
import { TaskStore } from '../core/tasks/task.store';
import { UiStateService } from '../core/ui/ui-state.service';
import { SettingsDialog } from '../features/settings/settings.dialog';
import { TaskFormDialog } from '../features/tasks/task-form.dialog';
import { LanguagePicker } from '../core/i18n/language-picker';
import { ThemeToggle } from '../core/theme/theme-toggle';

/** Signed-in layout: top bar, navigation, the routed page and the shared dialogs. */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, TaskFormDialog, SettingsDialog, LanguagePicker, ThemeToggle],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './shell.component.html'
})
export class ShellComponent {
  protected readonly store = inject(TaskStore);
  protected readonly ui = inject(UiStateService);
  protected readonly i18n = inject(I18nService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  constructor() {
    void this.store.load();
  }

  async signOut(): Promise<void> {
    await this.auth.signOut();
    this.store.reset();
    this.ui.closeAll();
    void this.router.navigateByUrl('/login');
  }
}
