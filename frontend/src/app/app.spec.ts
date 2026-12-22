import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';

describe('App', () => {
  it('renders the shell with brand, router outlet and toast container', async () => {
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('.brand')?.textContent).toBe('ABLSoft');
    expect(el.querySelector('.section')?.textContent).toBe('Inventory');
    expect(el.querySelector('router-outlet')).not.toBeNull();
    expect(el.querySelector('app-toast-container')).not.toBeNull();
  });

  it('lazy loads the dashboard at the root and redirects unknown routes', async () => {
    expect(routes[0].path).toBe('');
    const component = await (routes[0].loadComponent as () => Promise<unknown>)();
    expect((component as { name: string }).name).toContain('DashboardPage');
    expect(routes[1]).toEqual({ path: '**', redirectTo: '' });
  });
});
