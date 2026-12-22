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
        <span class="brand"><span class="logo" aria-hidden="true">▦</span> ABLSoft Inventory</span>
      </div>
    </header>
    <main class="container">
      <router-outlet />
    </main>
    <app-toast-container />
  `,
  styles: `
    .app-bar { background: var(--color-surface); border-bottom: 1px solid var(--color-border); margin-bottom: var(--space-6); }
    .app-bar-inner { display: flex; align-items: center; height: 3.5rem; }
    .brand { font-weight: 700; display: flex; gap: var(--space-2); align-items: center; }
    .logo { color: var(--color-primary); font-size: 1.3rem; }
    main { padding-bottom: var(--space-10); }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {}
