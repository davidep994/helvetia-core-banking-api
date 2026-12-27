import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService } from '../api.service';

@Component({
  selector: 'app-login',
  imports: [FormsModule],
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class Login {
  private api = inject(ApiService);
  private router = inject(Router);

  email = '';
  password = '';
  loading = signal(false);
  error = signal<string | null>(null);

  submit(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.login(this.email.trim(), this.password).subscribe({
      next: response => {
        this.api.saveSession(response);
        this.router.navigate(['/dashboard']);
      },
      error: err => {
        this.loading.set(false);
        this.error.set(err.status === 401
          ? 'Email or password is incorrect.'
          : 'The bank is waking up (free tier). Please wait a moment and try again.');
      },
    });
  }

  demoLogin(email: string, password: string): void {
    this.email = email;
    this.password = password;
    this.submit();
  }

  demoAnna(): void {
    const email = window.location.hostname === 'localhost'
      ? 'anna.local@example.ch'
      : 'anna.muster@example.ch';

    this.demoLogin(email, 'anna-demo-2026');
  }
}
