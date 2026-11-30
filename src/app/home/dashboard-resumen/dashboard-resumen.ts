import { Component, OnInit, inject, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { NgxChartsModule, Color, ScaleType, LegendPosition } from '@swimlane/ngx-charts';
import { environment } from '../../../environments/environment';

const MESES = ['Ene', 'Feb', 'Mar', 'Abr', 'May', 'Jun', 'Jul', 'Ago', 'Sep', 'Oct', 'Nov', 'Dic'];

@Component({
  selector: 'app-dashboard-resumen',
  standalone: true,
  imports: [CommonModule, RouterLink, NgxChartsModule],
  templateUrl: './dashboard-resumen.html',
  styleUrl: './dashboard-resumen.css'
})
export class DashboardResumen implements OnInit {
  private http = inject(HttpClient);

  cargando = signal(true);
  hayError = signal(false);

  // Tarjetas de arriba
  totalElementos = signal(0);
  totalActivos = signal(0);
  totalMantenimiento = signal(0);
  totalAccesorios = signal(0);

  // Datos de las gráficas y listas
  distribucionEstado = signal<{ name: string; value: number }[]>([]);
  movimientosMensuales = signal<{ name: string; series: { name: string; value: number }[] }[]>([]);
  ultimosMovimientos = signal<any[]>([]);
  accesoriosBajos = signal<any[]>([]);

  hayMovimientos = computed(() =>
    this.movimientosMensuales().some(mes => mes.series.some(s => s.value > 0))
  );

  // Colores: Altas azul, Bajas verde
  esquemaMovimientos: Color = {
    name: 'movimientos',
    selectable: true,
    group: ScaleType.Ordinal,
    domain: ['#1e40af', '#16a34a']
  };

  // Colores del donut, en el orden de los estados: Activo, En préstamo, Mantenimiento, Baja
  coloresEstado = ['#16a34a', '#1e40af', '#f97316', '#93c5fd'];
  esquemaEstados: Color = {
    name: 'estados',
    selectable: true,
    group: ScaleType.Ordinal,
    domain: this.coloresEstado
  };

  posicionLeyenda = LegendPosition.Below;

  // El eje Y solo muestra números enteros (no hay "1.5 equipos")
  soloEnteros = (valor: number): string => (Number.isInteger(valor) ? String(valor) : '');

  ngOnInit(): void {
    this.cargarDashboard();
  }

  private cargarDashboard(): void {
    this.http.get<any>(`${environment.apiUrl}/dashboard/resumen`).subscribe({
      next: (res) => {
        if (res.success && res.data) {
          const d = res.data;

          this.totalElementos.set(d.inventario.total);
          this.totalActivos.set(d.inventario.activos);
          this.totalMantenimiento.set(d.inventario.en_mantenimiento);
          this.totalAccesorios.set(d.inventario.accesorios);
          this.distribucionEstado.set(d.inventario.distribucion_estado ?? []);

          // Siempre mostramos los 12 meses, aunque algunos no tengan movimientos
          const porMes = new Map<number, any>(
            (d.movimientos_mensuales ?? []).map((m: any) => [m.mes, m])
          );
          this.movimientosMensuales.set(
            MESES.map((nombre, i) => ({
              name: nombre,
              series: [
                { name: 'Altas', value: porMes.get(i + 1)?.altas ?? 0 },
                { name: 'Bajas', value: porMes.get(i + 1)?.bajas ?? 0 }
              ]
            }))
          );

          this.ultimosMovimientos.set(d.ultimos_movimientos ?? []);
          this.accesoriosBajos.set(d.accesorios_stock_bajo ?? []);
        }
        this.cargando.set(false);
      },
      error: (err) => {
        console.error('Error cargando el panel de inventario:', err);
        this.hayError.set(true);
        this.cargando.set(false);
      }
    });
  }

  porcentaje(valor: number): number {
    const total = this.totalElementos();
    return total > 0 ? Math.round((valor * 100) / total) : 0;
  }

  etiquetaMovimiento(tipo: string): string {
    if (!tipo) return '';
    const texto = tipo.toLowerCase();
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }

  claseMovimiento(tipo: string): string {
    const t = (tipo || '').toLowerCase();
    if (t.includes('mantenimiento')) return 'pnl-mov-naranja';
    if (t.includes('baja')) return 'pnl-mov-rojo';
    if (t.includes('alta') || t.includes('restaur')) return 'pnl-mov-verde';
    return 'pnl-mov-azul';
  }
}
