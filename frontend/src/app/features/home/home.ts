import { Component, computed, effect, inject } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatProgressBar } from '@angular/material/progress-bar';
import { Router } from '@angular/router';
import { ROLE_LABELS } from '../../core/auth/role-labels';
import { Session } from '../../core/auth/session';
import { destinationsFor } from '../../core/navigation';

/** Sends people straight to their work. Those without any see who they are signed in as. */
@Component({
  selector: 'pt-home',
  imports: [MatButton, MatProgressBar],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  protected readonly me = inject(Session).me;

  protected readonly roles = computed(() =>
    this.me.hasValue() ? this.me.value().roles.map((role) => ROLE_LABELS[role]) : [],
  );

  constructor() {
    const router = inject(Router);
    effect(() => {
      const [start] = this.me.hasValue() ? destinationsFor(this.me.value()) : [];
      if (start) {
        void router.navigateByUrl(start.path, { replaceUrl: true });
      }
    });
  }
}
