import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { oidcConfigLoader } from './auth.config';

describe('sign-in configuration', () => {
  it('takes the issuer from config.json and only sends tokens to our API', async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });

    const loader = TestBed.runInInjectionContext(oidcConfigLoader);
    const loaded = firstValueFrom(loader.loadConfigs());
    TestBed.inject(HttpTestingController)
      .expectOne('/config.json')
      .flush({ issuer: 'https://login.example/realms/paper-trail' });

    expect(await loaded).toEqual([
      expect.objectContaining({
        authority: 'https://login.example/realms/paper-trail',
        responseType: 'code',
        secureRoutes: ['/api/'],
      }),
    ]);
  });
});
