import { Component, input } from '@angular/core';
import { CastVote } from '../api/models';
import { VOTE_LABELS } from './permit-labels';

/** Who voted how on an appeal, and why. For staff only. */
@Component({
  selector: 'pt-vote-list',
  template: `
    <ul>
      @for (vote of votes(); track vote.member) {
        <li>
          <strong>{{ vote.member }}:</strong> {{ labels[vote.vote] }}
          <p>{{ vote.reason }}</p>
        </li>
      }
    </ul>
  `,
  styles: `
    ul {
      display: grid;
      gap: 0.5rem;
      margin: 0.5rem 0 0;
      padding: 0;
      list-style: none;
    }

    p {
      margin: 0;
      max-width: 65ch;
      overflow-wrap: anywhere;
      white-space: pre-line;
    }
  `,
})
export class VoteList {
  readonly votes = input.required<CastVote[]>();

  protected readonly labels = VOTE_LABELS;
}
