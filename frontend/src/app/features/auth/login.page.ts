import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  input,
  signal,
  viewChild
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthMode, AuthResult, AuthService } from '../../core/auth/auth.service';
import { HumanCheckComponent, HumanCheckService } from '../../core/auth/human-check';
import { TranslationKey } from '../../core/i18n/en';
import { I18nService } from '../../core/i18n/i18n.service';
import { LanguagePicker } from '../../core/i18n/language-picker';

export const PASSWORD_MIN = 12;
export const PASSWORD_MAX = 72;
/** Matches the server: one new code a minute at most. */
export const RESEND_WAIT_SECONDS = 60;

/** login/register: the usual forms. verify: type the sign-up code. forgot/reset: ask for a reset code, then use it. */
export type AuthStep = AuthMode | 'verify' | 'forgot' | 'reset';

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
  private readonly heading = viewChild.required<ElementRef<HTMLElement>>('heading');
  private readonly injector = inject(Injector);
  protected readonly i18n = inject(I18nService);

  /** ?reason=expired when the interceptor signed the user out. */
  readonly reason = input<string | undefined>();

  readonly step = signal<AuthStep>('login');
  /** The sign-in / sign-up mode, for the parts of the page that only know those two. */
  readonly mode = computed<AuthMode>(() => (this.step() === 'register' ? 'register' : 'login'));
  readonly busy = signal(false);
  readonly serverError = signal<TranslationKey | null>(null);
  /** A friendly note above the form, e.g. "a new code is on its way". */
  readonly notice = signal<TranslationKey | null>(null);
  readonly expired = computed(() => this.reason() === 'expired');
  /** Turnstile site key for sign-up; null while unknown or when the server has the check switched off. */
  readonly humanCheckKey = signal<string | null>(null);
  readonly humanCheckToken = signal<string | null>(null);
  /** Whether the server sends email codes (sign-up confirmation and "Forgot password?"). */
  readonly emailCodes = signal(false);
  /** Seconds until another code may be requested. */
  readonly resendWait = signal(0);
  /** The address the code went to, as typed. */
  readonly codeEmail = signal('');

  readonly lengthParams = { min: PASSWORD_MIN, max: PASSWORD_MAX };
  readonly titles: Record<AuthStep, TranslationKey> = {
    login: 'login.welcome',
    register: 'login.create',
    verify: 'login.verifyTitle',
    forgot: 'login.forgotTitle',
    reset: 'login.resetTitle'
  };

  readonly form = new FormGroup({
    email: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.email, Validators.maxLength(254)] }),
    password: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(PASSWORD_MIN), Validators.maxLength(PASSWORD_MAX)]
    }),
    /** Sign-up only: must repeat the password (checked here; the server never sees it). */
    confirmPassword: new FormControl('', { nonNullable: true }),
    /** Honeypot: hidden from people and assistive tech, so only sign-up bots fill it in (the server rejects those). */
    website: new FormControl('', { nonNullable: true })
  });

  readonly codeForm = new FormGroup({
    code: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(/^\d{6}$/)] }),
    newPassword: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(PASSWORD_MIN), Validators.maxLength(PASSWORD_MAX)]
    }),
    confirmNewPassword: new FormControl('', { nonNullable: true })
  });

  readonly submitLabel = computed<TranslationKey>(() => {
    switch (this.step()) {
      case 'register':
        return 'login.register';
      case 'verify':
        return 'login.confirm';
      case 'forgot':
        return 'login.sendCode';
      case 'reset':
        return 'login.savePassword';
      default:
        return 'login.signIn';
    }
  });

  private timer?: ReturnType<typeof setInterval>;

  constructor() {
    void this.humanCheck.options().then(options => this.emailCodes.set(options.emailCodes));
    inject(DestroyRef).onDestroy(() => clearInterval(this.timer));
  }

  toggleMode(): void {
    this.go(this.step() === 'login' ? 'register' : 'login');
    if (this.step() === 'register') {
      void this.humanCheck.siteKey().then(key => this.humanCheckKey.set(key));
    }
  }

  /** Moves to another step and clears the messages and code fields of the last one. */
  go(step: AuthStep): void {
    this.step.set(step);
    this.serverError.set(null);
    this.notice.set(null);
    this.humanCheckToken.set(null);
    this.codeForm.reset();
    this.form.controls.confirmPassword.reset();
    // The form changed under the keyboard user's feet: start them at the new heading.
    afterNextRender(() => this.heading().nativeElement.focus(), { injector: this.injector });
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

  /** True once the repeat field was left (or the form sent) and it differs from the password above it. */
  mismatch(which: 'register' | 'reset'): boolean {
    const [password, repeat] =
      which === 'register'
        ? [this.form.controls.password, this.form.controls.confirmPassword]
        : [this.codeForm.controls.newPassword, this.codeForm.controls.confirmNewPassword];
    return repeat.touched && repeat.value !== password.value;
  }

  codeError(name: 'code' | 'newPassword'): string | null {
    const control = this.codeForm.controls[name];
    if (!control.touched || control.valid) return null;
    if (name === 'code') return this.i18n.t('login.err.code');
    if (control.hasError('required')) return this.i18n.t('login.err.passwordRequired');
    return this.i18n.t('login.err.passwordLength', this.lengthParams);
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

  submit(): Promise<void> {
    switch (this.step()) {
      case 'verify':
        return this.confirmCode();
      case 'forgot':
        return this.sendResetCode();
      case 'reset':
        return this.saveNewPassword();
      default:
        return this.signInOrUp();
    }
  }

  async resend(): Promise<void> {
    if (this.busy() || this.resendWait() > 0) return;
    this.busy.set(true);
    const email = this.codeEmail();
    const result = this.step() === 'reset' ? await this.auth.forgotPassword(email) : await this.auth.resendCode(email);
    this.busy.set(false);
    this.serverError.set(result.ok ? null : result.message);
    this.notice.set(result.ok ? 'login.codeSent' : null);
    if (result.ok) this.startResendWait();
  }

  private async signInOrUp(): Promise<void> {
    if (this.form.invalid || (this.mode() === 'register' && this.form.controls.confirmPassword.value !== this.form.controls.password.value)) {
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
    if (result.needsCode) {
      this.awaitCode('verify', email);
      if (!result.ok) this.notice.set('auth.err.notVerified');
      return;
    }
    if (result.ok) {
      this.form.reset();
      await this.router.navigateByUrl('/board');
    } else {
      this.serverError.set(result.message);
      this.form.controls.password.reset();
      this.form.controls.confirmPassword.reset();
      if (register) this.humanCheckWidget()?.reset();
    }
  }

  private async sendResetCode(): Promise<void> {
    const email = this.form.controls.email;
    if (email.invalid) {
      email.markAsTouched();
      return;
    }
    if (this.busy()) return;
    this.busy.set(true);
    this.serverError.set(null);
    const result = await this.auth.forgotPassword(email.value);
    this.busy.set(false);
    if (result.ok) {
      this.awaitCode('reset', email.value);
    } else {
      this.serverError.set(result.message);
    }
  }

  private async confirmCode(): Promise<void> {
    const code = this.codeForm.controls.code;
    if (code.invalid) {
      code.markAsTouched();
      return;
    }
    await this.finish(() => this.auth.verifyEmail(this.codeEmail(), code.value));
  }

  private async saveNewPassword(): Promise<void> {
    const { confirmNewPassword, newPassword: typed } = this.codeForm.getRawValue();
    if (this.codeForm.invalid || confirmNewPassword !== typed) {
      this.codeForm.markAllAsTouched();
      return;
    }
    const { code, newPassword } = this.codeForm.getRawValue();
    await this.finish(() => this.auth.resetPassword(this.codeEmail(), code, newPassword));
  }

  private async finish(attempt: () => Promise<AuthResult>): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.serverError.set(null);
    this.notice.set(null);
    const result = await attempt();
    this.busy.set(false);
    if (result.ok) {
      this.form.reset();
      this.codeForm.reset();
      await this.router.navigateByUrl('/board');
    } else {
      this.serverError.set(result.message);
      this.codeForm.controls.code.reset();
    }
  }

  private awaitCode(step: 'verify' | 'reset', email: string): void {
    this.go(step);
    this.codeEmail.set(email.trim());
    this.form.controls.password.reset();
    this.form.controls.confirmPassword.reset();
    this.startResendWait();
  }

  private startResendWait(): void {
    clearInterval(this.timer);
    this.resendWait.set(RESEND_WAIT_SECONDS);
    this.timer = setInterval(() => {
      this.resendWait.update(seconds => Math.max(0, seconds - 1));
      if (this.resendWait() === 0) clearInterval(this.timer);
    }, 1000);
  }
}
