import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../service/auth.service';

/**
 * Para rutas con :rol. Comprueba que el de la URL sea el real, porque si no
 * cualquiera vería otro panel escribiéndolo a mano.
 */
export const rolUrlGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.isAutenticado()) {
    router.navigate(['/login']);
    return false;
  }

  const rolActual = authService.getRol();
  const rolSolicitado = route.paramMap.get('rol');

  if (rolActual === rolSolicitado) {
    return true;
  }

  router.navigate(['/home', rolActual || 'Docente']);
  return false;
};