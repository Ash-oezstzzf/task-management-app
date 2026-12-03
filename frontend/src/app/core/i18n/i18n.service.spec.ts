import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { EN } from './en';
import { DICTIONARIES, I18nService, LANGUAGES, initialLanguage } from './i18n.service';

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
    expect(initialLanguage(null, 'fr-FR')).toBe('fr');
    expect(initialLanguage('es', 'hi-IN')).toBe('es');
    expect(initialLanguage(null, 'pt-BR')).toBe('en');
    expect(initialLanguage('xx', undefined)).toBe('en');
  });

  it('fills in parameters and leaves unknown placeholders alone', () => {
    i18n.lang.set('en');
    expect(i18n.t('log.added', { title: 'Plan', assignee: 'Ada' })).toBe('Added “Plan” for Ada.');
    expect(i18n.t('card.moveTo', {})).toBe('Move to {status}');
  });

  it('switches language, saves the choice and updates <html lang>', () => {
    i18n.lang.set('en');
    i18n.use('de');
    TestBed.tick();
    expect(i18n.t('nav.signOut')).toBe('Abmelden');
    expect(i18n.status('IN_PROGRESS')).toBe('In Arbeit');
    expect(i18n.locale()).toBe('de-DE');
    expect(document.documentElement.lang).toBe('de');
    expect(localStorage.getItem('taskflow-lang')).toBe('de');

    i18n.use('hi');
    TestBed.tick();
    expect(i18n.locale()).toBe('hi-IN');
    expect(document.documentElement.lang).toBe('hi');
    i18n.use('klingon');
    expect(i18n.lang()).toBe('hi');
  });

  it('uses the right plural form', () => {
    i18n.lang.set('en');
    expect(i18n.plural('activity.count', 1)).toBe('1 action this session');
    expect(i18n.plural('activity.count', 3)).toBe('3 actions this session');
    expect(i18n.plural('activity.count', 0)).toBe('0 actions this session');
    i18n.lang.set('fr');
    expect(i18n.plural('activity.count', 0)).toBe('0 action pendant cette session');
    expect(i18n.plural('activity.count', 2)).toBe('2 actions pendant cette session');
  });

  for (const { code } of LANGUAGES) {
    it(`${code} defines exactly the English keys, none empty, with the same placeholders`, () => {
      const dictionary = DICTIONARIES[code];
      const placeholders = (text: string) => (text.match(/\{\w+\}/g) ?? []).sort().join(',');
      expect(Object.keys(dictionary).sort()).toEqual(Object.keys(EN).sort());
      for (const key of Object.keys(EN) as (keyof typeof EN)[]) {
        expect(dictionary[key].trim(), key).not.toBe('');
        expect(placeholders(dictionary[key]), key).toBe(placeholders(EN[key]));
      }
    });
  }
});
