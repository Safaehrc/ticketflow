import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { EventApiService } from '../../core/event-api.service';
import { apiErrorMessage } from '../../core/api-error';
import { EventSummary } from '../../core/models';

@Component({
  selector: 'app-event-list',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink],
  templateUrl: './event-list.component.html',
  styleUrl: './event-list.component.scss',
})
export class EventListComponent implements OnInit {
  private readonly api = inject(EventApiService);

  readonly events = signal<EventSummary[]>([]);
  readonly totalEvents = signal(0);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly query = signal('');
  readonly city = signal('');
  readonly category = signal('');
  readonly categories = signal<string[]>([]);
  readonly page = signal(0);
  readonly totalPages = signal(0);

  ngOnInit(): void {
    this.loadEvents();
  }

  search(): void {
    this.page.set(0);
    this.loadEvents();
  }

  selectCategory(category: string): void {
    this.category.set(category);
    this.page.set(0);
    this.loadEvents();
  }

  changePage(page: number): void {
    if (page >= 0 && page < this.totalPages()) {
      this.page.set(page);
      this.loadEvents();
    }
  }

  clearFilters(): void {
    this.query.set('');
    this.city.set('');
    this.category.set('');
    this.page.set(0);
    this.loadEvents();
  }

  private loadEvents(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.search({ q: this.query(), city: this.city(), category: this.category(), page: this.page() }).subscribe({
      next: (page) => {
        this.events.set(page.content);
        this.totalEvents.set(page.totalElements);
        this.totalPages.set(page.totalPages);
        if (this.categories().length === 0) {
          this.categories.set(
            [...new Set(page.content.map((event) => event.category).filter((category) => Boolean(category)))].sort(),
          );
        }
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Les événements ne sont pas disponibles pour le moment.'));
        this.loading.set(false);
      },
    });
  }
}
