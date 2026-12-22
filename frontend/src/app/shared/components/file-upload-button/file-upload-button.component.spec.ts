import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FileUploadButtonComponent } from './file-upload-button.component';

describe('FileUploadButtonComponent', () => {
  let fixture: ComponentFixture<FileUploadButtonComponent>;
  let element: HTMLElement;

  beforeEach(async () => {
    fixture = TestBed.createComponent(FileUploadButtonComponent);
    element = fixture.nativeElement;
    await fixture.whenStable();
  });

  const button = () => element.querySelector('[data-testid="import-button"]') as HTMLButtonElement;
  const input = () => element.querySelector('[data-testid="file-input"]') as HTMLInputElement;

  it('renders a prominent Import data button with an icon, accepting Excel files', () => {
    expect(button().textContent?.trim()).toBe('Import data');
    expect(button().querySelector('app-icon')).not.toBeNull();
    expect(button().classList).toContain('btn-primary');
    expect(input().accept).toBe('.xlsx,.xls');
  });

  it('opens the native file picker', () => {
    const click = vi.spyOn(input(), 'click');
    button().click();
    expect(click).toHaveBeenCalled();
  });

  it('emits the chosen file and resets the input so the same file can be picked again', () => {
    const emitted: File[] = [];
    fixture.componentInstance.fileSelected.subscribe((f) => emitted.push(f));
    const file = new File(['x'], 'stock.xlsx');
    Object.defineProperty(input(), 'files', { value: { item: () => file }, configurable: true });
    input().dispatchEvent(new Event('change'));
    expect(emitted).toEqual([file]);
    expect(input().value).toBe('');
  });

  it('does not emit when the picker is cancelled', () => {
    const emitted: File[] = [];
    fixture.componentInstance.fileSelected.subscribe((f) => emitted.push(f));
    Object.defineProperty(input(), 'files', { value: { item: () => null }, configurable: true });
    input().dispatchEvent(new Event('change'));
    expect(emitted).toEqual([]);
  });

  it('shows the busy label and disables the button while busy', async () => {
    fixture.componentRef.setInput('busy', true);
    fixture.componentRef.setInput('busyLabel', 'Uploading…');
    await fixture.whenStable();
    expect(button().disabled).toBe(true);
    expect(button().textContent).toContain('Uploading…');
    expect(button().getAttribute('aria-busy')).toBe('true');
  });
});
