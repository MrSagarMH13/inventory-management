import { ChangeDetectionStrategy, Component, ElementRef, input, output, viewChild } from '@angular/core';
import { IconComponent } from '../icon/icon.component';

/**
 * Prominent button that opens the native file picker and emits the chosen file. The input
 * is reset after each pick so selecting the same file again still emits (needed to tell the
 * user a file was already processed).
 */
@Component({
  selector: 'app-file-upload-button',
  imports: [IconComponent],
  template: `
    <input
      #fileInput
      type="file"
      class="visually-hidden"
      [accept]="accept()"
      (change)="onFileChange($event)"
      tabindex="-1"
      aria-hidden="true"
      data-testid="file-input"
    />
    <button
      type="button"
      class="btn btn-primary"
      [disabled]="disabled() || busy()"
      [attr.aria-busy]="busy()"
      (click)="open()"
      data-testid="import-button"
    >
      @if (busy()) {
        <span class="spinner" aria-hidden="true"></span>
        {{ busyLabel() }}
      } @else {
        <app-icon name="upload" />
        {{ label() }}
      }
    </button>
  `,
  styles: `
    :host { display: inline-block; }
    .spinner {
      width: 0.875rem; height: 0.875rem; border-radius: 50%;
      border: 2px solid currentColor; border-right-color: transparent;
      animation: spin 0.7s linear infinite; display: inline-block;
    }
    @keyframes spin { to { transform: rotate(360deg); } }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FileUploadButtonComponent {
  readonly label = input('Import data');
  readonly busyLabel = input('Importing…');
  readonly accept = input('.xlsx,.xls');
  readonly disabled = input(false);
  readonly busy = input(false);

  readonly fileSelected = output<File>();

  private readonly fileInput = viewChild.required<ElementRef<HTMLInputElement>>('fileInput');

  open(): void {
    this.fileInput().nativeElement.click();
  }

  protected onFileChange(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.item(0);
    input.value = '';
    if (file) {
      this.fileSelected.emit(file);
    }
  }
}
