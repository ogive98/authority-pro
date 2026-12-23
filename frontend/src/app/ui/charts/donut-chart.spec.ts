import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { initI18nTesting, provideI18nTesting } from '../../core/i18n/i18n.testing';
import { ChartDatum, donutLayout, formatShare } from './chart-model';
import { DonutChartComponent } from './donut-chart';

function render(data: ChartDatum[]) {
  TestBed.configureTestingModule({
    imports: [DonutChartComponent],
    providers: provideI18nTesting(),
  });
  initI18nTesting('en');
  const fixture = TestBed.createComponent(DonutChartComponent);
  fixture.componentRef.setInput('heading', 'Permissions');
  fixture.componentRef.setInput('ariaLabel', 'Permissions per module');
  fixture.componentRef.setInput('emptyLabel', 'No data to display.');
  fixture.componentRef.setInput('totalLabel', 'Total');
  fixture.componentRef.setInput('data', data);
  fixture.detectChanges();
  return fixture;
}

describe('DonutChartComponent', () => {
  beforeEach(() => TestBed.resetTestingModule());

  const data: ChartDatum[] = [
    { id: 'runtime', label: 'runtime', value: 3 },
    { id: 'identity', label: 'identity', value: 1 },
  ];

  it('renders an accessible svg with one segment and legend entry per datum', () => {
    const fixture = render(data);
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('figcaption')?.textContent?.trim()).toBe('Permissions');
    const svg = element.querySelector('svg');
    expect(svg?.getAttribute('role')).toBe('img');
    expect(svg?.getAttribute('aria-label')).toBe('Permissions per module');
    expect(element.querySelector('.donut-total')?.textContent?.trim()).toBe('4');
    expect(element.querySelector('.donut-caption')?.textContent?.trim()).toBe('Total');
    const expected = donutLayout(data);
    const segments = Array.from(element.querySelectorAll('.donut-segment'));
    expect(segments).toHaveLength(2);
    expect(segments[0].getAttribute('class')).toContain('series-1');
    expect(segments[0].getAttribute('stroke-dasharray')).toBe(expected.segments[0].dashArray);
    expect(segments[1].getAttribute('class')).toContain('series-2');
    expect(Number(segments[1].getAttribute('stroke-dashoffset'))).toBeCloseTo(
      expected.segments[1].dashOffset,
    );
    const legend = Array.from(element.querySelectorAll('.legend-item'));
    expect(legend).toHaveLength(2);
    expect(legend[0].textContent).toContain('runtime');
    expect(legend[0].textContent).toContain('3');
    expect(legend[0].textContent).toContain(formatShare(0.75, 'en-GB'));
    expect(legend[1].textContent).toContain('identity');
    expect(legend[1].textContent).toContain(formatShare(0.25, 'en-GB'));
  });

  it('shows the empty label when no value is positive', () => {
    const fixture = render([
      { id: 'runtime', label: 'runtime', value: 0 },
      { id: 'identity', label: 'identity', value: 0 },
    ]);
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('svg')).toBeNull();
    expect(element.querySelector('.chart-empty')?.textContent?.trim()).toBe('No data to display.');
  });
});
