import { Injectable } from '@angular/core';
import QRCode from 'qrcode';
import { Booking, EventDetail, Ticket } from './models';

@Injectable({ providedIn: 'root' })
export class TicketPdfService {
  async download(booking: Booking, event: EventDetail | undefined, tickets: Ticket[]): Promise<void> {
    const { jsPDF } = await import('jspdf');
    const validTickets = [...tickets]
      .filter((ticket) => ticket.status === 'VALID')
      .sort((a, b) => a.ticketNumber - b.ticketNumber);
    if (validTickets.length === 0) {
      throw new Error('Aucun billet valide à exporter pour cette réservation.');
    }

    const pdf = new jsPDF({ orientation: 'landscape', unit: 'mm', format: 'a4' });
    const pageWidth = pdf.internal.pageSize.getWidth();
    const pageHeight = pdf.internal.pageSize.getHeight();
    const eventDate = event?.startsAt
      ? new Intl.DateTimeFormat('fr-FR', { dateStyle: 'long' }).format(new Date(event.startsAt))
      : 'Date à confirmer';
    const venue = event ? `${event.venue.name}, ${event.venue.city}` : 'Lieu à confirmer';

    for (const [index, ticket] of validTickets.entries()) {
      if (index > 0) {
        pdf.addPage();
      }

      const qr = await QRCode.toDataURL(ticket.ticketCode, {
        errorCorrectionLevel: 'M',
        margin: 1,
        width: 480,
      });

      pdf.setFillColor(23, 63, 48);
      pdf.rect(0, 0, pageWidth, pageHeight, 'F');
      pdf.setFillColor(255, 255, 255);
      pdf.rect(pageWidth * 0.7, 0, pageWidth * 0.3, pageHeight, 'F');
      pdf.setDrawColor(169, 197, 181);
      pdf.setLineDashPattern([1.5, 1.5], 0);
      pdf.line(pageWidth * 0.7, 12, pageWidth * 0.7, pageHeight - 12);
      pdf.setLineDashPattern([], 0);

      pdf.setTextColor(255, 255, 255);
      pdf.setFont('helvetica', 'bold');
      pdf.setFontSize(18);
      pdf.text('ticketflow', 14, 23);
      pdf.setFillColor(210, 238, 224);
      pdf.roundedRect(pageWidth * 0.56, 14, 28, 10, 5, 5, 'F');
      pdf.setTextColor(25, 76, 53);
      pdf.setFontSize(10);
      pdf.text('VALIDE', pageWidth * 0.56 + 14, 20.5, { align: 'center' });

      pdf.setTextColor(255, 255, 255);
      pdf.setFontSize(27);
      const eventTitle = pdf.splitTextToSize(event?.title || booking.eventTitle, pageWidth * 0.58);
      pdf.text(eventTitle, 14, 50, { lineHeightFactor: 1.08 });

      const factsY = 50 + eventTitle.length * 12 + 11;
      pdf.setTextColor(173, 205, 187);
      pdf.setFontSize(9);
      pdf.text('DATE DU SPECTACLE', 14, factsY);
      pdf.text('HEURE', 62, factsY);
      pdf.text('LIEU', 105, factsY);
      pdf.setTextColor(255, 255, 255);
      pdf.setFontSize(11);
      pdf.text(eventDate, 14, factsY + 7);
      pdf.text(
        event?.startsAt
          ? new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' }).format(new Date(event.startsAt))
          : 'À confirmer',
        62,
        factsY + 7,
      );
      pdf.text(pdf.splitTextToSize(venue, pageWidth * 0.25), 105, factsY + 7);

      const footerY = pageHeight - 33;
      pdf.setDrawColor(107, 145, 122);
      pdf.line(14, footerY - 12, pageWidth * 0.66, footerY - 12);
      pdf.setTextColor(255, 255, 255);
      pdf.setFont('helvetica', 'bold');
      pdf.setFontSize(32);
      pdf.text(String(ticket.ticketNumber), 14, footerY + 3);
      pdf.setFontSize(12);
      pdf.text(`entrée ${booking.tierName || 'Standard'}`, 29, footerY + 2);
      pdf.setFontSize(20);
      pdf.text(
        new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'MAD', maximumFractionDigits: 0 })
          .format(booking.unitPrice),
        pageWidth * 0.66,
        footerY - 1,
        { align: 'right' },
      );
      pdf.setTextColor(173, 205, 187);
      pdf.setFontSize(9);
      pdf.text(`Réf. ${booking.bookingReference} · Billet ${ticket.ticketNumber}/${ticket.ticketCount}`,
        pageWidth * 0.66, footerY + 6, { align: 'right' });

      pdf.setTextColor(23, 49, 39);
      pdf.setFont('helvetica', 'bold');
      pdf.setFontSize(14);
      pdf.text('PRÉSENTEZ À L’ENTRÉE', pageWidth * 0.85, 25, { align: 'center' });
      const qrSize = 62;
      const qrX = pageWidth * 0.85 - qrSize / 2;
      const qrY = (pageHeight - qrSize) / 2 - 2;
      pdf.setFillColor(239, 245, 240);
      pdf.roundedRect(qrX - 4, qrY - 4, qrSize + 8, qrSize + 8, 4, 4, 'F');
      pdf.addImage(qr, 'PNG', qrX, qrY, qrSize, qrSize);
      pdf.setFont('helvetica', 'normal');
      pdf.setFontSize(8);
      pdf.text(pdf.splitTextToSize(ticket.ticketCode, pageWidth * 0.24), pageWidth * 0.85, qrY + qrSize + 12, {
        align: 'center',
      });
    }

    const safeReference = booking.bookingReference.replace(/[^a-zA-Z0-9-]/g, '-');
    pdf.save(`ticketflow-${safeReference}.pdf`);
  }
}
