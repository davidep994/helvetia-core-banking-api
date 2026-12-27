import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { ApiService } from './api.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const api = inject(ApiService);
  const router = inject(Router);
  const token = api.token;
  const authorized = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;
  return next(authorized).pipe(
    catchError(error => {
      if (error.status === 401 && !req.url.includes('/api/auth/login')) {
        api.logout();
        router.navigate(['/login']);
      }
      return throwError(() => error);
    }),
  );
};
