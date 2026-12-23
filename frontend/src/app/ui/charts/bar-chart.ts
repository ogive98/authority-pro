import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { I18nService } from '../../core/i18n/i18n.service';
import { ChartDatum, barLayout, formatCount } from './chart-model';

@Component({
  selector: 'app-bar-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './bar-chart.html',
  styleUrl: './bar-chart.css',
})
export class BarChartComponent {
  private readonly i18n = inject(I18nService);

  readonly heading = input.required<string>();
  readonly ariaLabel = input.required<string>();
  readonly emptyLabel = input.required<string>();
  readonly data = input<readonly ChartDatum[]>([]);

  readonly bars = computed(() => {
    const locale = this.i18n.locale();
    return barLayout(this.data()).map((bar) => ({
      ...bar,
      displayValue: formatCount(bar.value, locale),
    }));
  });
}
