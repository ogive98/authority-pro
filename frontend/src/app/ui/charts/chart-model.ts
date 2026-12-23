export const SERIES_COUNT = 5;
export const DONUT_RADIUS = 42;
export const DONUT_STROKE = 14;
export const DONUT_CIRCUMFERENCE = 2 * Math.PI * DONUT_RADIUS;

export interface ChartDatum {
  id: string;
  label: string;
  value: number;
}

export interface ChartBar extends ChartDatum {
  percent: number;
}

export interface ChartSegment extends ChartDatum {
  series: number;
  share: number;
  dashArray: string;
  dashOffset: number;
}

export interface DonutLayout {
  total: number;
  segments: ChartSegment[];
}

function finite(value: number): number {
  return Number.isFinite(value) ? value : 0;
}

export function barLayout(data: readonly ChartDatum[]): ChartBar[] {
  const max = data.reduce((current, datum) => Math.max(current, finite(datum.value)), 0);
  return data.map((datum) => {
    const value = finite(datum.value);
    return {
      ...datum,
      value,
      percent: max > 0 ? Math.max(0, (value / max) * 100) : 0,
    };
  });
}

export function donutLayout(data: readonly ChartDatum[]): DonutLayout {
  const positive = data.map((datum) => ({ datum, value: Math.max(0, finite(datum.value)) }));
  const total = positive.reduce((sum, item) => sum + item.value, 0);
  if (total <= 0) return { total: 0, segments: [] };
  let offset = 0;
  const segments = positive.map(({ datum, value }, index) => {
    const share = value / total;
    const length = share * DONUT_CIRCUMFERENCE;
    const segment: ChartSegment = {
      ...datum,
      value,
      series: (index % SERIES_COUNT) + 1,
      share,
      dashArray: `${length} ${DONUT_CIRCUMFERENCE - length}`,
      dashOffset: -offset,
    };
    offset += length;
    return segment;
  });
  return { total, segments };
}

export function formatCount(value: number, locale: string): string {
  return new Intl.NumberFormat(locale, { maximumFractionDigits: 0 }).format(value);
}

export function formatShare(share: number, locale: string): string {
  return new Intl.NumberFormat(locale, { style: 'percent', maximumFractionDigits: 0 }).format(
    share,
  );
}
