import { DatePipe } from '@angular/common';
import { Component, ElementRef, ViewChild, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { apiErrorMessage } from '../../core/api-error';
import { AssistantApiService } from '../../core/assistant-api.service';

interface ChatMessage {
  role: 'user' | 'assistant';
  content: string;
  timestamp: Date;
}

@Component({
  selector: 'app-assistant',
  imports: [DatePipe, FormsModule],
  templateUrl: './assistant.component.html',
  styleUrl: './assistant.component.scss',
})
export class AssistantComponent {
  private readonly api = inject(AssistantApiService);

  @ViewChild('messageInput') private messageInput?: ElementRef<HTMLTextAreaElement>;

  readonly message = signal('');
  readonly messages = signal<ChatMessage[]>([
    {
      role: 'assistant',
      content: 'Bonjour ! Je peux vous aider à trouver un événement ou à consulter le statut de vos réservations.',
      timestamp: new Date(),
    },
  ]);
  readonly sending = signal(false);
  readonly error = signal<string | null>(null);

  send(): void {
    const content = this.message().trim();
    if (!content || this.sending()) {
      return;
    }

    this.message.set('');
    this.error.set(null);
    this.messages.update((messages) => [...messages, { role: 'user', content, timestamp: new Date() }]);
    this.sending.set(true);
    this.api.chat(content).subscribe({
      next: (reply) => {
        this.messages.update((messages) => [
          ...messages,
          { role: 'assistant', content: reply.answer, timestamp: new Date() },
        ]);
        this.sending.set(false);
        queueMicrotask(() => this.messageInput?.nativeElement.focus());
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'L’assistant est momentanément indisponible.'));
        this.sending.set(false);
      },
    });
  }

  onKeydown(event: Event): void {
    if (event instanceof KeyboardEvent && !event.shiftKey && !event.isComposing) {
      event.preventDefault();
      this.send();
    }
  }
}
