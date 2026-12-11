import { Component } from '@angular/core';
import { ListaMisReservasComponent } from '../components/lista-mis-reservas/lista-mis-reservas';

@Component({
  selector: 'app-gestion-reservas-page',
  standalone: true,
  imports: [ListaMisReservasComponent],
  template: '<app-lista-mis-reservas [modoGestion]="true"></app-lista-mis-reservas>',
  styles: [':host { display:block; width:100%; }']
})
export class GestionReservasPageComponent {}
