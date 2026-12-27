import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { apiErrorMessage } from '../../core/api-error';
import { AccountApiService } from '../../core/account-api.service';
import { CustomerProfile } from '../../core/models';

@Component({
  selector: 'app-my-account',
  imports: [DatePipe, ReactiveFormsModule],
  templateUrl: './my-account.component.html',
  styleUrl: './my-account.component.scss',
})
export class MyAccountComponent implements OnInit {
  private readonly api = inject(AccountApiService);
  private readonly fb = inject(FormBuilder).nonNullable;

  readonly profile = signal<CustomerProfile | null>(null);
  readonly telegramLink = signal<{ code: string; expiresAt: string; instructions: string } | null>(null);
  readonly profileLoading = signal(true);
  readonly saving = signal(false);
  readonly telegramBusy = signal(false);
  readonly error = signal<string | null>(null);
  readonly success = signal<string | null>(null);

  readonly form = this.fb.group({
    firstName: ['', Validators.required],
    lastName: ['', Validators.required],
    email: ['', [Validators.required, Validators.email]],
    phone: [''],
  });

  ngOnInit(): void {
    this.loadProfile();
  }

  saveProfile(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }

    this.saving.set(true);
    this.error.set(null);
    this.success.set(null);
    const value = this.form.getRawValue();
    this.api
      .updateProfile({
        firstName: value.firstName.trim(),
        lastName: value.lastName.trim(),
        email: value.email.trim(),
        phone: value.phone.trim() || null,
      })
      .subscribe({
        next: (profile) => {
          this.profile.set(profile);
          this.success.set('Vos informations ont été enregistrées.');
          this.saving.set(false);
        },
        error: (error: unknown) => {
          this.error.set(apiErrorMessage(error, 'Impossible de mettre à jour votre profil.'));
          this.saving.set(false);
        },
      });
  }

  createTelegramLink(): void {
    if (this.telegramBusy()) {
      return;
    }
    this.telegramBusy.set(true);
    this.error.set(null);
    this.api.createTelegramLink().subscribe({
      next: (link) => {
        this.telegramLink.set(link);
        this.telegramBusy.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de générer un code Telegram.'));
        this.telegramBusy.set(false);
      },
    });
  }

  unlinkTelegram(): void {
    if (this.telegramBusy()) {
      return;
    }
    this.telegramBusy.set(true);
    this.error.set(null);
    this.api.unlinkTelegram().subscribe({
      next: () => {
        this.telegramLink.set(null);
        this.success.set('Le compte Telegram a été délié.');
        this.telegramBusy.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de délier le compte Telegram.'));
        this.telegramBusy.set(false);
      },
    });
  }

  private loadProfile(): void {
    this.api.profile().subscribe({
      next: (profile) => {
        this.profile.set(profile);
        this.form.patchValue({
          firstName: profile.firstName,
          lastName: profile.lastName,
          email: profile.email,
          phone: profile.phone ?? '',
        });
        this.profileLoading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(apiErrorMessage(error, 'Impossible de charger votre profil.'));
        this.profileLoading.set(false);
      },
    });
  }

}
