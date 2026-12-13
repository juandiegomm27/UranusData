import { Component, OnInit } from '@angular/core';
import { RouterOutlet, Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { HeaderPrivado } from './layout/header/header-privado';
import { Sidebar } from './layout/sidebar/sidebar';
import { FondoService } from './core/service/fondo';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, CommonModule, HeaderPrivado, Sidebar],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class AppComponent implements OnInit {
  rutaActual = '';
  rutasProtegidas = ['/home', '/modulos', '/perfil', '/usuario', '/prestamos-activos', '/prestamos', '/reserva'];

  // FondoService se inyecta aunque no se use: es providedIn 'root' y su
  // constructor es el que arranca el tema. Sin esto no se aplica en público.
  constructor(private router: Router, private fondoService: FondoService) {}
  ngOnInit() {
    this.router.events.subscribe(() => {
      this.rutaActual = this.router.url;
    });
  }

  estaEnRutaProtegida(): boolean {
    return this.rutasProtegidas.some(ruta => this.rutaActual.startsWith(ruta));
  }
}
