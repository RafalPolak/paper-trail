import { Component, input } from '@angular/core';
import { Tone } from './tone';

/** The state of a case in one or two words. */
@Component({
  selector: 'pt-status-chip',
  template: `<ng-content />`,
  host: { '[class]': 'tone()' },
  styles: `
    :host {
      display: inline-block;
      padding: 0.125rem 0.625rem;
      border-radius: var(--mat-sys-corner-small);
      background: var(--mat-sys-surface-container-high);
      color: var(--pt-muted);
      font: var(--mat-sys-label-large);
      white-space: nowrap;
    }

    :host(.good) {
      background: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }

    :host(.attention) {
      background: var(--pt-attention);
      color: var(--pt-on-attention);
    }

    :host(.bad) {
      background: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
    }
  `,
})
export class StatusChip {
  readonly tone = input<Tone>('neutral');
}
