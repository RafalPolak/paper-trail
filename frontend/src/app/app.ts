import { Component, computed, inject } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { destinationsFor } from './core/navigation';
import { Session } from './core/auth/session';

/** The frame around every page: name, navigation, user and sign-out. */
@Component({
  selector: 'pt-root',
  imports: [MatButton, RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly session = inject(Session);
  protected readonly destinations = computed(() =>
    this.session.me.hasValue() ? destinationsFor(this.session.me.value()) : [],
  );

  /** The router would take a plain link to an anchor for a link to the start page. */
  protected skip(event: Event, content: HTMLElement): void {
    event.preventDefault();
    content.focus();
  }
}
