import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { TranslationKey } from '../../core/i18n/en';
import { I18nService } from '../../core/i18n/i18n.service';
import { TaskStore } from '../../core/tasks/task.store';
import { UiStateService } from '../../core/ui/ui-state.service';
import { PASSWORD_MAX, PASSWORD_MIN } from '../auth/login.page';

/**
 * The account part of the settings dialog: change the password (which signs out every other device) and
 * sign out everywhere. Demo accounts have no known password, so they only get the second.
 */
@Component({
  selector: 'app-account-settings',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="account-settings" aria-labelledby="account-title">
      <h3 id="account-title">{{ i18n.t('account.heading') }}</h3>
      <p class="settings-copy">{{ i18n.t('account.signedInAs', { email: email() }) }}</p>

      @if (demo()) {
        <p class="settings-copy">{{ i18n.t('account.demoNote') }}</p>
      } @else {
        <form [formGroup]="form" (ngSubmit)="change()" novalidate>
          <label for="account-current">{{ i18n.t('account.current') }}</label>
          <input
            id="account-current"
            type="password"
            formControlName="currentPassword"
            autocomplete="current-password"
            [attr.maxlength]="lengthParams.max"
            [attr.aria-invalid]="form.controls.currentPassword.touched && form.controls.currentPassword.invalid ? 'true' : null" />
          <label for="account-new">{{ i18n.t('login.newPassword') }}</label>
          <input
            id="account-new"
            type="password"
            formControlName="newPassword"
            autocomplete="new-password"
            [attr.maxlength]="lengthParams.max"
            [attr.aria-invalid]="newPasswordError() ? 'true' : null"
            [attr.aria-describedby]="newPasswordError() ? 'account-new-error' : 'account-new-hint'" />
          @if (newPasswordError()) {
            <small class="field-error" id="account-new-error">{{ i18n.t('login.err.passwordLength', lengthParams) }}</small>
          } @else {
            <small class="auth-hint" id="account-new-hint">{{ i18n.t('login.passwordHint', lengthParams) }}</small>
          }
          <label for="account-confirm">{{ i18n.t('login.confirmNewPassword') }}</label>
          <input
            id="account-confirm"
            type="password"
            formControlName="confirmPassword"
            autocomplete="new-password"
            [attr.maxlength]="lengthParams.max"
            [attr.aria-invalid]="mismatch() ? 'true' : null"
            [attr.aria-describedby]="mismatch() ? 'account-confirm-error' : null" />
          @if (mismatch()) {
            <small class="field-error" id="account-confirm-error">{{ i18n.t('login.err.mismatch') }}</small>
          }
          @if (error(); as key) {
            <p class="error" role="alert">{{ i18n.t(key) }}</p>
          }
          <p class="account-status" role="status">{{ changed() ? i18n.t('account.changed') : '' }}</p>
          <button class="secondary" type="submit" [disabled]="busy()">
            {{ i18n.t(busy() ? 'login.wait' : 'account.change') }}
          </button>
        </form>
      }

      <div class="account-everywhere">
        <span><b>{{ i18n.t('account.everywhere') }}</b><small>{{ i18n.t('account.everywhereHint') }}</small></span>
        <button class="secondary" type="button" (click)="signOutEverywhere()" [disabled]="busy()">
          {{ i18n.t('account.everywhere') }}
        </button>
      </div>
    </section>
  `
})
export class AccountSettings {
  protected readonly i18n = inject(I18nService);
  private readonly auth = inject(AuthService);
  private readonly store = inject(TaskStore);
  private readonly ui = inject(UiStateService);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly lengthParams = { min: PASSWORD_MIN, max: PASSWORD_MAX };
  protected readonly email = computed(() => this.auth.session()?.email ?? '');
  protected readonly demo = computed(() => this.email().endsWith('@demo.invalid'));
  protected readonly busy = signal(false);
  protected readonly error = signal<TranslationKey | null>(null);
  protected readonly changed = signal(false);

  protected readonly form = this.fb.group({
    currentPassword: ['', [Validators.required, Validators.maxLength(PASSWORD_MAX)]],
    newPassword: ['', [Validators.required, Validators.minLength(PASSWORD_MIN), Validators.maxLength(PASSWORD_MAX)]],
    confirmPassword: ['', Validators.required]
  });

  protected newPasswordError(): boolean {
    const control = this.form.controls.newPassword;
    return control.touched && control.invalid;
  }

  protected mismatch(): boolean {
    const { newPassword, confirmPassword } = this.form.controls;
    return confirmPassword.touched && confirmPassword.value !== newPassword.value;
  }

  async change(): Promise<void> {
    this.changed.set(false);
    this.error.set(null);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.mismatch() || this.busy()) return;
    const { currentPassword, newPassword } = this.form.getRawValue();
    this.busy.set(true);
    const result = await this.auth.changePassword(currentPassword, newPassword);
    this.busy.set(false);
    if (result.ok) {
      this.form.reset();
      this.changed.set(true);
    } else {
      this.error.set(result.message);
    }
  }

  async signOutEverywhere(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    const ok = await this.auth.signOutEverywhere();
    this.busy.set(false);
    if (!ok) {
      this.error.set('auth.err.offline');
      return;
    }
    this.store.reset();
    this.ui.closeAll();
    void this.router.navigateByUrl('/login');
  }
}
