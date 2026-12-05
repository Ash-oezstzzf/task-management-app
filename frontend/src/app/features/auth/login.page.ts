import { ChangeDetectionStrategy, Component, computed, inject, input, signal, viewChild } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthMode, AuthService } from '../../core/auth/auth.service';
import { HumanCheckComponent, HumanCheckService } from '../../core/auth/human-check';
import { TranslationKey } from '../../core/i18n/en';
import { I18nService } from '../../core/i18n/i18n.service';
import { LanguagePicker } from '../../core/i18n/language-picker';

export const PASSWORD_MIN = 12;
export const PASSWORD_MAX = 72;

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, HumanCheckComponent, LanguagePicker],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './login.page.html'
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly humanCheck = inject(HumanCheckService);
  private readonly humanCheckWidget = viewChild(HumanCheckComponent);
  protected readonly i18n = inject(I18nService);

  /** ?reason=expired when the interceptor signed the user out. */
  readonly reason = input<string | undefined>();

  readonly mode = signal<AuthMode>('login');
  readonly busy = signal(false);
  readonly serverError = signal<TranslationKey | null>(null);
  readonly expired = computed(() => this.reason() === 'expired');
  /** Turnstile site key for sign-up; null while unknown or when the server has the check switched off. */
  readonly humanCheckKey = signal<string | null>(null);
  readonly humanCheckToken = signal<string | null>(null);

  readonly lengthParams = { min: PASSWORD_MIN, max: PASSWORD_MAX };

  readonly form = new FormGroup({
    email: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.email, Validators.maxLength(254)] }),
    password: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(PASSWORD_MIN), Validators.maxLength(PASSWORD_MAX)]
    }),
    /** Honeypot: hidden from people and assistive tech, so only sign-up bots fill it in (the server rejects those). */
    website: new FormControl('', { nonNullable: true })
  });

  toggleMode(): void {
    this.mode.update(mode => (mode === 'login' ? 'register' : 'login'));
    this.serverError.set(null);
    this.humanCheckToken.set(null);
    if (this.mode() === 'register') {
      void this.humanCheck.siteKey().then(key => this.humanCheckKey.set(key));
    }
  }

  /** Message for a field once the user has touched it, or null. */
  fieldError(name: 'email' | 'password'): string | null {
    const control = this.form.controls[name];
    if (!control.touched || control.valid) return null;
    if (control.hasError('required')) return this.i18n.t(name === 'email' ? 'login.err.emailRequired' : 'login.err.passwordRequired');
    if (control.hasError('email')) return this.i18n.t('login.err.emailInvalid');
    if (control.hasError('minlength') || control.hasError('maxlength')) return this.i18n.t('login.err.passwordLength', this.lengthParams);
    return this.i18n.t('login.err.field');
  }

  async tryDemo(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.serverError.set(null);
    const result = await this.auth.startDemo();
    this.busy.set(false);
    if (result.ok) {
      await this.router.navigateByUrl('/board');
    } else {
      this.serverError.set(result.message);
    }
  }

  async submit(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (this.busy()) return;
    const register = this.mode() === 'register';
    if (register && this.humanCheckKey() && !this.humanCheckToken()) {
      this.serverError.set('auth.err.humanCheck');
      return;
    }
    this.busy.set(true);
    this.serverError.set(null);
    const { email, password, website } = this.form.getRawValue();
    const result = await this.auth.authenticate(this.mode(), email, password, website, register ? this.humanCheckToken() : null);
    this.busy.set(false);
    if (result.ok) {
      this.form.reset();
      await this.router.navigateByUrl('/board');
    } else {
      this.serverError.set(result.message);
      this.form.controls.password.reset();
      if (register) this.humanCheckWidget()?.reset();
    }
  }
}
