import {Component, inject, signal} from '@angular/core';
import {ActivatedRoute} from '@angular/router';

/**
 * A single placeholder page (M10 Task 4) backing the footer's legal links. The
 * title and blurb come from the route's `data`, so one component serves Terms,
 * Privacy, Code of Conduct, and Contact. These are honest stubs to be filled in
 * before Faela opens to the public; Task 6 will mirror them on the public site.
 */
@Component({
  selector: 'app-legal',
  imports: [],
  templateUrl: './legal.html',
  styleUrl: './legal.css',
})
export class Legal {
  private route = inject(ActivatedRoute);

  title = signal('');
  blurb = signal('');
  email = signal('');

  constructor() {
    // Subscribe (not snapshot) so navigating between legal pages — which reuses
    // this component instance — refreshes the content.
    this.route.data.subscribe(data => {
      this.title.set(data['title'] ?? 'Faela');
      this.blurb.set(data['blurb'] ?? '');
      this.email.set(data['email'] ?? '');
    });
  }
}
