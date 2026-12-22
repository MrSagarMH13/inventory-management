import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/** The app's only icon set: 1.5px line icons on a 16px grid. Add a path here to add an icon. */
const PATHS = {
  upload: 'M8 10.5V2.5M5 5.5l3-3 3 3M2.5 10.5v2a1 1 0 0 0 1 1h9a1 1 0 0 0 1-1v-2',
  download: 'M8 2.5v8M5 7.5l3 3 3-3M2.5 10.5v2a1 1 0 0 0 1 1h9a1 1 0 0 0 1-1v-2',
  'chevron-left': 'M10 3.5 5.5 8l4.5 4.5',
  'chevron-right': 'M6 3.5 10.5 8 6 12.5',
  'chevrons-left': 'M8.5 3.5 4 8l4.5 4.5M12.5 3.5 8 8l4.5 4.5',
  'chevrons-right': 'M3.5 3.5 8 8l-4.5 4.5M7.5 3.5 12 8l-4.5 4.5',
  'arrow-up': 'M8 12.5v-9M4.5 7 8 3.5 11.5 7',
  'arrow-down': 'M8 3.5v9M4.5 9 8 12.5 11.5 9',
  sort: 'M5.5 6 8 3.5 10.5 6M5.5 10 8 12.5 10.5 10',
  refresh: 'M13 8a5 5 0 1 1-1.46-3.54M13 2.5v3h-3',
  close: 'M4 4l8 8M12 4l-8 8',
} as const;

export type IconName = keyof typeof PATHS;

@Component({
  selector: 'app-icon',
  template: `
    <svg [attr.width]="size()" [attr.height]="size()" viewBox="0 0 16 16" fill="none" stroke="currentColor"
      stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">
      <path [attr.d]="path()" />
    </svg>
  `,
  styles: `:host { display: inline-flex; flex-shrink: 0; }`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class IconComponent {
  readonly name = input.required<IconName>();
  readonly size = input(16);
  protected readonly path = computed(() => PATHS[this.name()]);
}
