import { Component, inject, signal } from '@angular/core';
import { email, form, FormField, min, required } from '@angular/forms/signals';
import { IconoSvg } from '../ui/icono';
import {
  Alerta, Avatar, Avisos, Boton, Campo, ChipEstado, Confirmacion, Control, Encabezado, Esqueleto, Icono, Kpi, MontoPipe, Paginador,
  Tema, Vacio,
} from '../ui';

/** Catálogo vivo del sistema de diseño (solo en desarrollo): tokens y componentes con sus variantes. */
@Component({
  imports: [
    FormField, IconoSvg, Alerta, Avatar, Boton, Campo, ChipEstado, Control, Encabezado, Esqueleto, Kpi, MontoPipe, Paginador, Vacio,
  ],
  templateUrl: './catalogo.html',
  styleUrl: './catalogo.scss',
})
export class Catalogo {
  protected icono = Icono;
  protected tema = inject(Tema);
  private avisos = inject(Avisos);
  private confirmacion = inject(Confirmacion);
  protected cargando = signal(false);
  protected pagina = signal(1);
  protected resultado = signal('');

  protected colores = [
    ['fondo', 'Fondo de la app'], ['superficie', 'Tarjetas y tablas'], ['superficie-sutil', 'Cabeceras, rellenos'],
    ['borde', 'Bordes'], ['texto', 'Texto principal'], ['texto-suave', 'Texto secundario'], ['texto-tenue', 'Ayudas y metadatos'],
    ['accion', 'Acción principal'], ['accion-suave', 'Selección, activo'], ['exito', 'Éxito'], ['aviso', 'Aviso'], ['peligro', 'Peligro'], ['info', 'Información'],
  ];
  protected estados = ['ACTIVO', 'INACTIVO', 'SOLICITADO', 'APROBADO', 'DESEMBOLSADO', 'CANCELADO', 'RECHAZADO', 'PENDIENTE', 'PAGADA', 'FALLIDO', 'REVERSADO'];
  protected escala = [['3xl', 'Saldo destacado'], ['2xl', 'Título de página'], ['xl', ''], ['lg', 'Título de sección'], ['base', 'Texto de lectura'], ['md', 'Tablas y formularios'], ['sm', 'Etiquetas'], ['xs', 'Metadatos']];

  private modelo = signal({ nombre: '', email: '', monto: 0 });
  protected f = form(this.modelo, (p) => {
    required(p.nombre, { message: 'El nombre es obligatorio' });
    email(p.email, { message: 'Email inválido' });
    min(p.monto, 1, { message: 'Mínimo $1' });
  });

  simularCarga() {
    this.cargando.set(true);
    setTimeout(() => this.cargando.set(false), 1500);
  }

  aviso(tono: 'exito' | 'error' | 'info' | 'aviso') {
    const textos = { exito: ['Depósito registrado', '$250,00 en la cuenta 4000000001'], error: ['No se pudo desembolsar', 'El servicio de socios no responde'],
      info: ['Simulación actualizada', undefined], aviso: ['Pago sin confirmar', 'Reintenta o espera al reconciliador'] } as const;
    this.avisos[tono](textos[tono][0], textos[tono][1]);
  }

  async dialogo(tipo: 'normal' | 'peligro' | 'motivo') {
    if (tipo === 'motivo') {
      const m = await this.confirmacion.pedirMotivo({ titulo: 'Rechazar crédito #12', motivo: { etiqueta: 'Motivo del rechazo' }, confirmar: 'Rechazar', peligro: true });
      this.resultado.set(m ? `Motivo: ${m}` : 'Cancelado');
      return;
    }
    const ok = await this.confirmacion.confirmar(tipo === 'peligro'
      ? { titulo: 'Inactivar socio', mensaje: 'No podrá abrir cuentas ni solicitar créditos.', confirmar: 'Inactivar', peligro: true }
      : { titulo: 'Confirmar retiro', detalles: [['Monto', '$120,00'], ['Saldo después', '$380,00']], confirmar: 'Retirar' });
    this.resultado.set(ok ? 'Confirmado' : 'Cancelado');
  }
}
