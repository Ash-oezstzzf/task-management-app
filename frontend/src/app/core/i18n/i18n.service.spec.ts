import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { DE } from './de';
import { EN } from './en';
import { I18nService, initialLanguage } from './i18n.service';

describe('I18nService', () => {
  let i18n: I18nService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [provideZonelessChangeDetection()] });
    i18n = TestBed.inject(I18nService);
  });

  afterEach(() => localStorage.clear());

  it('prefers the saved language, then the browser language, then English', () => {
    expect(initialLanguage('de', 'en-US')).toBe('de');
    expect(initialLanguage(null, 'de-CH')).toBe('de');
    expect(initialLanguage(null, 'fr-FR')).toBe('en');
    expect(initialLanguage('xx', undefined)).toBe('en');
  });

  it('fills in parameters and leaves unknown placeholders alone', () => {
    i18n.lang.set('en');
    expect(i18n.t('log.added', { title: 'Plan', assignee: 'Ada' })).toBe('Added “Plan” for Ada.');
    expect(i18n.t('card.moveTo', {})).toBe('Move to {status}');
  });

  it('switches language, saves the choice and updates <html lang>', () => {
    i18n.lang.set('en');
    i18n.toggle();
    TestBed.tick();
    expect(i18n.t('nav.signOut')).toBe('Abmelden');
    expect(i18n.status('IN_PROGRESS')).toBe('In Arbeit');
    expect(i18n.locale()).toBe('de-DE');
    expect(document.documentElement.lang).toBe('de');
    expect(localStorage.getItem('taskflow-lang')).toBe('de');
  });

  it('uses the right plural form', () => {
    i18n.lang.set('en');
    expect(i18n.plural('activity.count', 1)).toBe('1 action this session');
    expect(i18n.plural('activity.count', 3)).toBe('3 actions this session');
  });

  it('has a German text for every English key, with the same placeholders', () => {
    for (const key of Object.keys(EN) as (keyof typeof EN)[]) {
      expect(DE[key], key).toBeTruthy();
      const placeholders = (text: string) => (text.match(/\{\w+\}/g) ?? []).sort().join(',');
      expect(placeholders(DE[key]), key).toBe(placeholders(EN[key]));
    }
  });
});
