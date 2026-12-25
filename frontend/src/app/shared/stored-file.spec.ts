import { render, SERVER_ERROR } from './render.testing';
import { StoredFile } from './stored-file';

const URL_PATH = '/api/applications/a1/documents/PHOTOS/content';

describe('StoredFile', () => {
  function open() {
    return render(StoredFile, {
      applicationId: 'a1',
      type: 'PHOTOS',
      document: { filename: 'photos.pdf', size: 4096, uploadedAt: '2026-06-01T10:00:00Z' },
    });
  }

  afterEach(() => vi.restoreAllMocks());

  it('downloads the file under its own name', async () => {
    URL.createObjectURL = vi.fn(() => 'blob:photos');
    URL.revokeObjectURL = vi.fn();
    let downloaded = '';
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      downloaded = `${this.download} from ${this.href}`;
    });
    const { element, http, settle } = open();
    expect(element.textContent).toContain('4 KB, sent 1 Jun 2026');

    element.querySelector('button')?.click();
    http.expectOne(URL_PATH).flush(new Blob(['%PDF-']));
    await settle();

    expect(downloaded).toBe('photos.pdf from blob:photos');
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:photos');
  });

  it('says so when the download fails', async () => {
    const { element, http, settle } = open();

    element.querySelector('button')?.click();
    http.expectOne(URL_PATH).flush(null, SERVER_ERROR);
    await settle();

    expect(element.querySelector('[role=alert]')?.textContent).toContain('Something went wrong');
    expect(element.querySelector('button')?.disabled).toBe(false);
  });
});
