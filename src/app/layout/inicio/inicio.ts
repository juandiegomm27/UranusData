import { Component, HostListener, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-inicio',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './inicio.html',
  styleUrl: './inicio.css'
})
export class Inicio {
  readonly menuAbierto = signal(false);

  alternarMenu(): void {
    this.menuAbierto.update(abierto => !abierto);
  }

  cerrarMenu(): void {
    this.menuAbierto.set(false);
  }

  /**
   * Las anclas se resuelven aquí y no con el router. La página vive en '/', así que
   * un href="#seccion" cuenta como navegar a la misma ruta y el router la recargaría.
   * El <a href> se conserva para que el teclado y el clic derecho sigan funcionando.
   */
  irASeccion(evento: Event, id: string): void {
    evento.preventDefault();
    this.cerrarMenu();
    document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  @HostListener('document:keydown.escape')
  cerrarConEscape(): void {
    this.cerrarMenu();
  }
}
