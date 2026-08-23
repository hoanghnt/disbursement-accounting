import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { errorInterceptor } from './core/interceptors/error.interceptor';
import { userContextInterceptor } from './core/interceptors/user-context.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // withComponentInputBinding feeds route params such as `:id` straight into component inputs,
    // so no screen has to read ActivatedRoute by hand.
    provideRouter(routes, withComponentInputBinding()),
    // No animations provider: Angular Material 21 no longer needs @angular/animations, its
    // transitions moved to CSS.
    // Interceptor order matters: attach identity first, wrap error handling outermost.
    provideHttpClient(withInterceptors([userContextInterceptor, errorInterceptor])),
  ],
};
