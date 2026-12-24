import { Component, computed, inject } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatProgressBar } from '@angular/material/progress-bar';
import { ROLE_LABELS } from '../../core/auth/role-labels';
import { Session } from '../../core/auth/session';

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
}
