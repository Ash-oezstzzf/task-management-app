import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthMode, AuthService } from '../../core/auth/auth.service';

export const PASSWORD_MIN = 12;
export const PASSWORD_MAX = 72;

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './login.page.html'
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** ?reason=expired when the interceptor signed the user out. */
  readonly reason = input<string | undefined>();

  readonly mode = signal<AuthMode>('login');
  readonly busy = signal(false);
  readonly serverError = signal<string | null>(null);
  readonly heading = computed(() => (this.mode() === 'login' ? 'Welcome back' : 'Create your account'));
  readonly notice = computed(() => (this.reason() === 'expired' ? 'Your session expired. Please sign in again.' : null));

  readonly passwordMin = PASSWORD_MIN;
  readonly passwordMax = PASSWORD_MAX;

  readonly form = new FormGroup({
    email: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.email, Validators.maxLength(254)] }),
    password: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(PASSWORD_MIN), Validators.maxLength(PASSWORD_MAX)]
    })
  });

  toggleMode(): void {
    this.mode.update(mode => (mode === 'login' ? 'register' : 'login'));
    this.serverError.set(null);
  }

  /** Message for a field once the user has touched it, or null. */
  fieldError(name: 'email' | 'password'): string | null {
    const control = this.form.controls[name];
    if (!control.touched || control.valid) return null;
    if (control.hasError('required')) return name === 'email' ? 'Enter your email address.' : 'Enter your password.';
    if (control.hasError('email')) return 'Enter a valid email address.';
    if (control.hasError('minlength') || control.hasError('maxlength')) return `Use ${PASSWORD_MIN} to ${PASSWORD_MAX} characters.`;
    return 'Check this field.';
  }

  async submit(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (this.busy()) return;
    this.busy.set(true);
    this.serverError.set(null);
    const { email, password } = this.form.getRawValue();
    const result = await this.auth.authenticate(this.mode(), email, password);
    this.busy.set(false);
    if (result.ok) {
      this.form.reset();
      await this.router.navigateByUrl('/board');
    } else {
      this.serverError.set(result.message);
      this.form.controls.password.reset();
    }
  }
}
