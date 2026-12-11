import { Component } from '@angular/core';
import { ListaMisReservasComponent } from '../../components/lista-mis-reservas/lista-mis-reservas';

@Component({
  selector: 'app-gestion-reservas-page',
  standalone: true,
  imports: [ListaMisReservasComponent],
  templateUrl: './gestion-reservas-page.html',
  styleUrl: './gestion-reservas-page.css'
})
export class GestionReservasPageComponent {}
