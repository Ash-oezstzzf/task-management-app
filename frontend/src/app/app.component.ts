import { ChangeDetectionStrategy, Component, DOCUMENT, afterNextRender, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="backdrop" aria-hidden="true">
      <div class="orb orb-violet"></div>
      <div class="orb orb-cyan"></div>
      <div class="orb orb-indigo"></div>
      <div class="grid-layer"></div>
    </div>
    <router-outlet />
  `
})
export class AppComponent {
  constructor() {
    const document = inject(DOCUMENT);
    // Parallax: publish the scroll position as --sy (once per frame); the CSS moves the glows by a
    // fraction of it. Nothing moves for visitors who prefer reduced motion.
    afterNextRender(() => {
      const view = document.defaultView;
      if (!view || view.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
      const root = document.documentElement;
      let queued = false;
      const update = () => {
        queued = false;
        root.style.setProperty('--sy', String(Math.round(view.scrollY)));
      };
      view.addEventListener('scroll', () => {
        if (!queued) {
          queued = true;
          view.requestAnimationFrame(update);
        }
      }, { passive: true });
      update();
    });
  }
}
