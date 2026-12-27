import { Component, input } from '@angular/core';

/** One labelled value. */
export interface Fact {
  label: string;
  value: string;
}

/** A list of labelled values, for reading. */
@Component({
  selector: 'pt-facts',
  template: `
    <dl>
      @for (fact of facts(); track fact.label) {
        <dt>{{ fact.label }}</dt>
        <dd>{{ fact.value }}</dd>
      }
    </dl>
  `,
  styles: `
    dl {
      display: grid;
      grid-template-columns: max-content minmax(0, 1fr);
      gap: 0.5rem 1.5rem;
      margin: 0;
    }

    dt {
      color: var(--pt-muted);
    }

    dd {
      margin: 0;
      max-width: 65ch;
      overflow-wrap: anywhere;
      white-space: pre-line;
      font-variant-numeric: tabular-nums;
    }
  `,
})
export class Facts {
  readonly facts = input.required<Fact[]>();
}
