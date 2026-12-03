import { Routes } from '@angular/router';
import { signedInGuard, signedOutGuard } from './core/auth/auth.guards';

export const routes: Routes = [
  {
    path: 'login',
    title: 'title.login',
    canMatch: [signedOutGuard],
    loadComponent: () => import('./features/auth/login.page').then(m => m.LoginPage)
  },
  {
    path: '',
    canMatch: [signedInGuard],
    loadComponent: () => import('./layout/shell.component').then(m => m.ShellComponent),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'board' },
      {
        path: 'board',
        title: 'title.board',
        loadComponent: () => import('./features/board/board.page').then(m => m.BoardPage)
      },
      {
        path: 'activity',
        title: 'title.activity',
        loadComponent: () => import('./features/activity/activity.page').then(m => m.ActivityPage)
      }
    ]
  },
  { path: '**', redirectTo: '' }
];
