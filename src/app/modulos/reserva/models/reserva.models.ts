export interface ElementoDisponible {
  id_elemento: number;
  cod_elemento?: string;
  nombre_elemento: string;
  modelo?: string;
  descripcion?: string;
  tipo?: { tipo: string };
  ubicacion?: { ubicacion: string };
}

export interface AccesorioDisponible {
  id_stock: number;
  id_accesorio: number;
  cantidad_disponible: number;
  accesorio?: { nombre: string; modelo?: string; tipo?: string };
  ubicacion?: { ubicacion: string };
}

export interface DetalleReservaPayload {
  id_elemento?: number;
  id_stock?: number;
  cantidad: number;
}

export interface ReservaDetalle {
  id_detalle: number;
  id_elemento: number | null;
  id_stock: number | null;
  cantidad_solicitada: number;
  cantidad_entregada: number;
  cantidad_devuelta: number;
  elemento?: { nombre_elemento: string };
  stock?: { accesorio?: { nombre: string } };
}

export type EstadoCalculadoReserva = 'activa' | 'aprobada' | 'no_recogida' | 'en_prestamo' | 'rechazada';

export interface Reserva {
  id_Reserva: number;
  Num_estado: number;
  documento: string;
  fecha: string;
  plazo: string | null;
  estado?: { Num_estado: number; estado: string };
  detalles?: ReservaDetalle[];
  prestamo?: unknown;
  estado_calculado?: EstadoCalculadoReserva;
  docente?: { nombre: string; apellido: string };
}
