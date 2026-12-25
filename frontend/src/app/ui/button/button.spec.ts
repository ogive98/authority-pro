import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { ButtonComponent, ButtonVariant } from './button';

@Component({
  imports: [ButtonComponent],
  template: `<app-button
    [variant]="variant"
    [type]="type"
    [busy]="busy"
    [disabled]="disabled"
    [small]="small"
    [block]="block"
    [ariaLabel]="ariaLabel"
    [pressed]="pressed"
    [expanded]="expanded"
    [controls]="controls"
    >{{ label }}</app-button
  >`,
})
class ButtonHost {
  variant: ButtonVariant = 'secondary';
  type: 'button' | 'submit' | 'reset' = 'button';
  busy = false;
  disabled = false;
  small = false;
  block = false;
  ariaLabel: string | null = null;
  pressed: boolean | null = null;
  expanded: boolean | null = null;
  controls: string | null = null;
  label = '';
}

function render(options: Partial<ButtonHost> = {}, label = 'Enregistrer') {
  TestBed.configureTestingModule({ imports: [ButtonHost] });
  const fixture = TestBed.createComponent(ButtonHost);
  Object.assign(fixture.componentInstance, options, { label });
  fixture.detectChanges();
  const element = fixture.nativeElement as HTMLElement;
  return {
    fixture,
    host: fixture.componentInstance,
    element,
    button: () => element.querySelector('button') as HTMLButtonElement,
  };
}

describe('ButtonComponent', () => {
  beforeEach(() => TestBed.resetTestingModule());

  it('renders a native button with the projected label and the requested variant', () => {
    const { button } = render({ variant: 'primary', type: 'submit' }, 'Créer');
    const native = button();
    expect(native.getAttribute('type')).toBe('submit');
    expect(native.getAttribute('data-variant')).toBe('primary');
    expect(native.textContent?.trim()).toBe('Créer');
    expect(native.disabled).toBe(false);
    expect(native.getAttribute('aria-busy')).toBeNull();
    expect(native.querySelector('.spinner')).toBeNull();
  });

  it('defaults to a non-submitting secondary button', () => {
    const { button } = render();
    const native = button();
    expect(native.getAttribute('type')).toBe('button');
    expect(native.getAttribute('data-variant')).toBe('secondary');
    expect(native.hasAttribute('aria-busy')).toBe(false);
  });

  it('disables duplicate submission and keeps the label width while busy', () => {
    const { button } = render({ busy: true }, 'Connexion…');
    const native = button();
    expect(native.disabled).toBe(true);
    expect(native.getAttribute('aria-busy')).toBe('true');
    expect(native.querySelector('.spinner')?.getAttribute('aria-hidden')).toBe('true');
    expect(native.querySelector('.label')?.textContent?.trim()).toBe('Connexion…');
    expect(native.querySelector('.label')?.classList.contains('label--busy')).toBe(true);
  });

  it('is disabled without a busy indicator when disabled is set', () => {
    const { button } = render({ disabled: true }, 'Choisir');
    const native = button();
    expect(native.disabled).toBe(true);
    expect(native.getAttribute('aria-busy')).toBeNull();
    expect(native.querySelector('.spinner')).toBeNull();
  });

  it('exposes accessible names for icon-only use and toggle states', () => {
    const { button } = render(
      { ariaLabel: 'Charger plus', pressed: false, expanded: false, controls: 'panel-1' },
      '…',
    );
    const native = button();
    expect(native.getAttribute('aria-label')).toBe('Charger plus');
    expect(native.getAttribute('aria-pressed')).toBe('false');
    expect(native.getAttribute('aria-expanded')).toBe('false');
    expect(native.getAttribute('aria-controls')).toBe('panel-1');
  });

  it('reflects pressed, expanded and controls updates on the native button', () => {
    TestBed.configureTestingModule({ imports: [ButtonComponent] });
    const fixture = TestBed.createComponent(ButtonComponent);
    fixture.componentRef.setInput('pressed', false);
    fixture.componentRef.setInput('expanded', false);
    fixture.detectChanges();
    const native = (fixture.nativeElement as HTMLElement).querySelector(
      'button',
    ) as HTMLButtonElement;
    expect(native.getAttribute('aria-pressed')).toBe('false');
    expect(native.getAttribute('aria-expanded')).toBe('false');
    fixture.componentRef.setInput('pressed', true);
    fixture.componentRef.setInput('expanded', true);
    fixture.componentRef.setInput('controls', 'detail');
    fixture.detectChanges();
    expect(native.getAttribute('aria-pressed')).toBe('true');
    expect(native.getAttribute('aria-expanded')).toBe('true');
    expect(native.getAttribute('aria-controls')).toBe('detail');
  });

  it('applies block and small host/button classes', () => {
    const { element, button } = render({ block: true, small: true }, 'Fermer');
    expect(element.querySelector('app-button')?.classList.contains('block')).toBe(true);
    expect(button().classList.contains('control--small')).toBe(true);
  });

  it('lets a click on the inner button bubble to the host listener and blocks it while busy', () => {
    TestBed.configureTestingModule({ imports: [ButtonComponent] });
    const fixture = TestBed.createComponent(ButtonComponent);
    let clicks = 0;
    fixture.nativeElement.addEventListener('click', () => {
      clicks++;
    });
    fixture.detectChanges();
    const native = (fixture.nativeElement as HTMLElement).querySelector(
      'button',
    ) as HTMLButtonElement;
    native.click();
    expect(clicks).toBe(1);
    fixture.componentRef.setInput('busy', true);
    fixture.detectChanges();
    native.click();
    expect(clicks).toBe(1);
  });
});
