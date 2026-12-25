import { Appeal } from '../api/models';
import { AppealView } from './appeal-view';
import { render } from './render.testing';

const OPEN: Appeal = {
  grounds: 'The river is 200 metres away.',
  filedAt: '2026-06-10T10:00:00Z',
  reasons: [],
  votes: [],
};

describe('AppealView', () => {
  it('shows an open appeal', () => {
    const { element } = render(AppealView, { appeal: OPEN });

    expect(element.querySelector('pt-status-chip')?.textContent).toBe('Open');
    expect(element.textContent).toContain('200 metres');
    expect(element.querySelector('h3')).toBeNull();
  });

  it('tells applicants why, but not who voted', () => {
    const { element } = render(AppealView, {
      appeal: { ...OPEN, outcome: 'DISMISSED', reasons: ['The map is right.', 'It floods.'] },
    });

    expect(element.querySelector('.bad')?.textContent).toBe('Rejection confirmed');
    expect(element.textContent).toContain('The map is right.');
    expect(element.textContent).toContain('It floods.');
    expect(element.querySelector('pt-vote-list')).toBeNull();
  });

  it('shows the votes to staff instead', () => {
    const { element } = render(AppealView, {
      appeal: {
        ...OPEN,
        outcome: 'UPHELD',
        reasons: ['I measured it.'],
        votes: [
          {
            member: 'paula',
            vote: 'UPHOLD',
            reason: 'I measured it.',
            castAt: '2026-06-11T10:00:00Z',
          },
        ],
      },
    });

    const votes = element.querySelector('pt-vote-list')?.textContent;
    expect(votes).toContain('paula: Approve the project after all');
    expect(votes).toContain('I measured it.');
    expect(element.textContent).not.toContain('Why it ended like this');
  });
});
