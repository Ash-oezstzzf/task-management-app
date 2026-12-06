import { HttpClient } from '@angular/common/http';
import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injectable,
  OnDestroy,
  inject,
  input,
  output,
  signal,
  viewChild
} from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { I18nService } from '../i18n/i18n.service';

/** The parts of Cloudflare's Turnstile browser API this app uses. */
export interface Turnstile {
  render(container: HTMLElement, options: TurnstileOptions): string;
  reset(widgetId: string): void;
  remove(widgetId: string): void;
}

interface TurnstileOptions {
  sitekey: string;
  language?: string;
  callback: (token: string) => void;
  'expired-callback': () => void;
  'error-callback': () => void;
}

declare global {
  interface Window {
    turnstile?: Turnstile;
  }
}

/** Sign-in page settings from the server. emailCodes: sign-up confirmation and "Forgot password?" are on. */
export interface AuthOptions {
  siteKey: string | null;
  emailCodes: boolean;
}

const SCRIPT_URL = 'https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit';

/**
 * Cloudflare Turnstile for the sign-up form. The server says whether it is on (and with which public site key);
 * Cloudflare's script is only loaded when someone actually opens the sign-up form.
 */
@Injectable({ providedIn: 'root' })
export class HumanCheckService {
  private readonly http = inject(HttpClient);
  private optionsRequest?: Promise<AuthOptions>;
  private scriptRequest?: Promise<Turnstile>;

  /** What the server has switched on: the human check (with its public site key) and email codes. */
  options(): Promise<AuthOptions> {
    this.optionsRequest ??= firstValueFrom(this.http.get<Partial<AuthOptions> | null>('/api/auth/human-check')).then(
      config => ({ siteKey: config?.siteKey ?? null, emailCodes: config?.emailCodes === true }),
      () => {
        this.optionsRequest = undefined;
        return { siteKey: null, emailCodes: false };
      }
    );
    return this.optionsRequest;
  }

  /** The public site key, or null when the server has the human check switched off. */
  async siteKey(): Promise<string | null> {
    return (await this.options()).siteKey;
  }

  load(): Promise<Turnstile> {
    this.scriptRequest ??= new Promise<Turnstile>((resolve, reject) => {
      if (window.turnstile) {
        resolve(window.turnstile);
        return;
      }
      const script = document.createElement('script');
      script.src = SCRIPT_URL;
      script.onload = () => (window.turnstile ? resolve(window.turnstile) : reject(new Error('Turnstile did not start')));
      script.onerror = () => {
        this.scriptRequest = undefined;
        script.remove();
        reject(new Error('Turnstile could not be loaded'));
      };
      document.head.appendChild(script);
    });
    return this.scriptRequest;
  }
}

/** The Turnstile widget. Emits the token once the visitor passes, and null when it expires or fails. */
@Component({
  selector: 'app-human-check',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="human-check" #box></div>
    @if (unavailable()) {
      <p class="field-error" role="alert">{{ i18n.t('humanCheck.unavailable') }}</p>
    }
  `
})
export class HumanCheckComponent implements AfterViewInit, OnDestroy {
  protected readonly i18n = inject(I18nService);
  private readonly service = inject(HumanCheckService);
  private readonly box = viewChild.required<ElementRef<HTMLElement>>('box');

  readonly siteKey = input.required<string>();
  readonly token = output<string | null>();
  readonly unavailable = signal(false);

  private turnstile?: Turnstile;
  private widgetId?: string;
  private destroyed = false;

  async ngAfterViewInit(): Promise<void> {
    try {
      const turnstile = await this.service.load();
      if (this.destroyed) return;
      this.turnstile = turnstile;
      this.widgetId = turnstile.render(this.box().nativeElement, {
        sitekey: this.siteKey(),
        language: this.i18n.lang(),
        callback: token => this.token.emit(token),
        'expired-callback': () => this.token.emit(null),
        'error-callback': () => this.token.emit(null)
      });
    } catch {
      this.unavailable.set(true);
    }
  }

  /** A token is single-use: after a failed sign-up the visitor needs a fresh one. */
  reset(): void {
    if (this.turnstile && this.widgetId !== undefined) this.turnstile.reset(this.widgetId);
    this.token.emit(null);
  }

  ngOnDestroy(): void {
    this.destroyed = true;
    if (this.turnstile && this.widgetId !== undefined) this.turnstile.remove(this.widgetId);
  }
}
