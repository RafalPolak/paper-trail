import { HttpTestingController } from '@angular/common/http/testing';
import { Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { fakeSignIn } from '../core/auth/session.testing';

/** An answer for tests of what happens when the server fails. */
export const SERVER_ERROR = { status: 500, statusText: 'Server Error' };

/** Renders a page for a signed-in user. The test answers its requests through {@code http}. */
export function render<T>(component: Type<T>, inputs: Record<string, unknown> = {}) {
  TestBed.configureTestingModule({ providers: [...fakeSignIn().providers, provideRouter([])] });
  const fixture = TestBed.createComponent(component);
  Object.entries(inputs).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
  fixture.detectChanges();
  const element = fixture.nativeElement as HTMLElement;
  return {
    fixture,
    element,
    http: TestBed.inject(HttpTestingController),
    async settle() {
      // Gives promises after the response time to finish.
      await new Promise((resolve) => setTimeout(resolve));
      await fixture.whenStable();
      fixture.detectChanges();
    },
    write(selector: string, text: string) {
      const field = element.querySelector<HTMLInputElement>(selector);
      if (!field) {
        throw new Error(`No field ${selector}`);
      }
      field.value = text;
      field.dispatchEvent(new Event('input'));
    },
    send() {
      element.querySelector('form')?.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    },
  };
}
