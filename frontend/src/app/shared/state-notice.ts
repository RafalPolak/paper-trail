import { Component, input } from '@angular/core';
import { Tone } from './tone';

/** Tells people where their case stands and what they can do now. */
@Component({
  selector: 'pt-state-notice',
  template: `
    <strong>{{ heading() }}</strong>
    <ng-content />
  `,
  host: { role: 'status', '[class]': 'tone()' },
  styles: `
    :host {
      display: block;
      padding: 1rem;
      border-radius: var(--mat-sys-corner-medium);
      background: var(--mat-sys-surface-container-high);
      overflow-wrap: anywhere;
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

    strong {
      display: block;
      margin-bottom: 0.25rem;
    }

    :host ::ng-deep p {
      margin: 0.5rem 0 0;
      max-width: 65ch;
      white-space: pre-line;
    }

    :host ::ng-deep a {
      color: inherit;
    }
  `,
})
export class StateNotice {
  readonly heading = input.required<string>();
  readonly tone = input<Tone>('neutral');
}
