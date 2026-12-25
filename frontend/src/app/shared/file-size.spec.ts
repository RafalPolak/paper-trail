import { formatSize } from './file-size';

describe('formatSize', () => {
  it.each([
    [1, '1 KB'],
    [2048, '2 KB'],
    [1024 * 1024 - 1, '1024 KB'],
    [2.5 * 1024 * 1024, '2.5 MB'],
  ])('writes %d bytes as %s', (bytes, expected) => {
    expect(formatSize(bytes)).toBe(expected);
  });
});
