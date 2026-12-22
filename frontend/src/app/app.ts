import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ProgressBarComponent } from './shared/components/progress-bar/progress-bar.component';
import { ToastContainerComponent } from './shared/components/toast-container/toast-container.component';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ProgressBarComponent, ToastContainerComponent],
  template: `
    <app-progress-bar />
    <header class="app-bar">
      <div class="container app-bar-inner">
        <span class="brand">ABLSoft</span>
        <span class="divider" aria-hidden="true">/</span>
        <span class="section">Inventory</span>
      </div>
    </header>
    <main class="container">
      <router-outlet />
    </main>
    <app-toast-container />
  `,
  styles: `
    .app-bar { border-bottom: 1px solid var(--color-border); background: var(--color-surface); }
    .app-bar-inner { display: flex; align-items: center; gap: var(--space-2); height: 3rem; font-size: var(--text-sm); }
    .brand { font-weight: 700; letter-spacing: -0.01em; }
    .divider { color: var(--color-border-strong); }
    .section { color: var(--color-text-muted); }
    main { padding-top: var(--space-8); padding-bottom: var(--space-10); }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {}
