import { DOCUMENT } from '@angular/common';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { TaskPriority, TaskStatus } from '../tasks/task.model';
import { DE } from './de';
import { EN, TranslationKey } from './en';
import { ES } from './es';
import { FR } from './fr';
import { HI } from './hi';
import { IT } from './it';

/** The interface languages, each named in its own language, with the locale used for dates. */
export const LANGUAGES = [
  { code: 'en', name: 'English', locale: 'en-US' },
  { code: 'de', name: 'Deutsch', locale: 'de-DE' },
  { code: 'fr', name: 'Français', locale: 'fr-FR' },
  { code: 'it', name: 'Italiano', locale: 'it-IT' },
  { code: 'es', name: 'Español', locale: 'es-ES' },
  { code: 'hi', name: 'हिन्दी', locale: 'hi-IN' }
] as const;

export type Lang = (typeof LANGUAGES)[number]['code'];

const STORAGE_KEY = 'taskflow-lang';
export const DICTIONARIES: Record<Lang, Record<TranslationKey, string>> = { en: EN, de: DE, fr: FR, it: IT, es: ES, hi: HI };

export function isLang(value: string | null | undefined): value is Lang {
  return LANGUAGES.some(language => language.code === value);
}

/** Saved choice first, then the browser language, then English. */
export function initialLanguage(saved: string | null, browser: string | undefined): Lang {
  if (isLang(saved)) return saved;
  const prefix = browser?.toLowerCase().slice(0, 2);
  return isLang(prefix) ? prefix : 'en';
}

/**
 * Runtime translations without a library: the language is a signal, so every template that calls
 * t() re-renders when it changes. Values are inserted as text (never HTML), so translations and
 * parameters cannot inject markup.
 */
@Injectable({ providedIn: 'root' })
export class I18nService {
  private readonly document = inject(DOCUMENT);
  readonly lang = signal<Lang>(initialLanguage(readSaved(), this.document.defaultView?.navigator.language));
  /** Locale id for Angular's date pipe. */
  readonly locale = computed(() => LANGUAGES.find(language => language.code === this.lang())!.locale);
  private readonly pluralRules = computed(() => new Intl.PluralRules(this.locale()));

  constructor() {
    effect(() => {
      const lang = this.lang();
      this.document.documentElement.lang = lang;
      try {
        localStorage.setItem(STORAGE_KEY, lang);
      } catch {
        // Storage can be unavailable (private mode); the choice then lasts for this visit only.
      }
    });
  }

  /** Switches the interface language; unknown codes are ignored. */
  use(lang: string): void {
    if (isLang(lang)) this.lang.set(lang);
  }

  t(key: TranslationKey, params?: Record<string, string | number>): string {
    const text = DICTIONARIES[this.lang()][key] ?? EN[key] ?? key;
    if (!params) return text;
    return text.replace(/\{(\w+)\}/g, (match, name: string) => (name in params ? String(params[name]) : match));
  }

  /** "To do", "In Arbeit", ... */
  status(status: TaskStatus): string {
    return this.t(`status.${status}`);
  }

  /** "High priority", "Hohe Priorität", ... */
  priority(priority: TaskPriority): string {
    return this.t(`priority.${priority}`);
  }

  /** Short form for select options: "High", "Hoch", ... */
  priorityOption(priority: TaskPriority): string {
    return this.t(`priorityOption.${priority}`);
  }

  /**
   * Picks the singular or plural text for a count, by the language's own rules: French and Hindi
   * use the singular for 0 as well, English and German do not.
   */
  plural(base: 'activity.count', count: number): string {
    const form = this.pluralRules().select(count) === 'one' ? 'one' : 'other';
    return this.t(`${base}.${form}`, { count });
  }
}

function readSaved(): string | null {
  try {
    return localStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
}
