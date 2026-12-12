import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { SelectorCatalogoComponent } from '../../components/selector-catalogo/selector-catalogo';

@Component({
  selector: 'app-catalogo-disponible-page',
  standalone: true,
  imports: [CommonModule, RouterLink, SelectorCatalogoComponent],
  templateUrl: './catalogo-disponible-page.html',
  styleUrl: './catalogo-disponible-page.css'
})
export class CatalogoDisponiblePageComponent {}
