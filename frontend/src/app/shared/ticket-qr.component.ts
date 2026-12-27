import { Component, OnChanges, input, signal } from '@angular/core';
import QRCode from 'qrcode';

@Component({
  selector: 'app-ticket-qr',
  template: `
    <div class="ticket-qr">
      @if (image()) {
        <img [src]="image()" alt="QR code du billet" width="160" height="160" />
      } @else if (error()) {
        <span role="alert">{{ error() }}</span>
      } @else {
        <span role="status">Génération du QR code…</span>
      }
    </div>
  `,
  styles: `
    .ticket-qr {
      align-items: center;
      background: white;
      border: 1px solid #e3e8e2;
      border-radius: 0.6rem;
      display: flex;
      justify-content: center;
      min-height: 10rem;
      padding: 0.35rem;
      width: 10rem;
    }

    .ticket-qr img {
      height: 100%;
      image-rendering: pixelated;
      max-width: 100%;
      object-fit: contain;
      width: 100%;
    }

    .ticket-qr span {
      color: #68746a;
      font-size: 0.7rem;
      text-align: center;
    }
  `,
})
export class TicketQrComponent implements OnChanges {
  readonly code = input.required<string>();
  readonly image = signal<string | null>(null);
  readonly error = signal<string | null>(null);

  ngOnChanges(): void {
    void this.generate(this.code());
  }

  private async generate(code: string): Promise<void> {
    this.image.set(null);
    this.error.set(null);
    try {
      const image = await QRCode.toDataURL(code, {
        errorCorrectionLevel: 'M',
        margin: 1,
        width: 320,
      });
      if (this.code() === code) {
        this.image.set(image);
      }
    } catch {
      if (this.code() === code) {
        this.error.set('Le QR code de ce billet ne peut pas être affiché.');
      }
    }
  }
}
