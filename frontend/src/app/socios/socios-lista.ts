import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { IconoSvg } from '../ui/icono';
import { Sesion } from '../auth/sesion';
import { SociosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { EstadoSocio } from '../core/modelos';
import { Avatar, Boton, ChipEstado, Encabezado, ErrorComponent, Esqueleto, Icono, Paginador, Vacio } from '../ui';

@Component({
  imports: [FormsModule, RouterLink, DatePipe, IconoSvg, Avatar, Boton, ChipEstado, Encabezado, ErrorComponent, Esqueleto, Paginador, Vacio],
  template: `
    <app-encabezado titulo="Socios" subtitulo="Personas registradas en la cooperativa, con sus cuentas y créditos.">
      @if (puedeOperar()) {
        <a appBoton acciones routerLink="/socios/nuevo">
          <svg [appIcono]="icono.nuevoSocio" size="18"></svg>Nuevo socio
        </a>
      }
    </app-encabezado>

    <section class="tarjeta">
      <div class="filtros">
        <form class="buscador" role="search" (ngSubmit)="buscarCedula()">
          <svg [appIcono]="icono.buscar" size="16"></svg>
          <input class="control" name="cedula" [(ngModel)]="cedula" placeholder="Buscar por cédula y Enter"
                 inputmode="numeric" maxlength="10" aria-label="Buscar socio por cédula" />
        </form>
        <div class="segmentado" role="radiogroup" aria-label="Filtrar por estado">
          @for (o of opciones; track o.valor) {
            <button type="button" role="radio" [attr.aria-checked]="estado() === o.valor" (click)="filtrar(o.valor)">{{ o.etiqueta }}</button>
          }
        </div>
      </div>

      @if (error(); as e) { <div class="relleno"><app-error [error]="e" /></div> }

      <div class="tabla-contenedor">
        <table class="tabla">
          <caption class="sr-only">Listado de socios</caption>
          <thead>
            <tr><th scope="col">Socio</th><th scope="col">Cédula</th><th scope="col">Teléfono</th><th scope="col">Ingreso</th><th scope="col">Estado</th></tr>
          </thead>
          @if (socios.hasValue()) {
            <tbody>
              @for (s of socios.value().content; track s.id) {
                <tr>
                  <td>
                    <div class="persona">
                      <app-avatar [nombre]="s.nombres + ' ' + s.apellidos" />
                      <div class="lineas">
                        <a [routerLink]="['/socios', s.id]">{{ s.apellidos }} {{ s.nombres }}</a>
                        <span class="secundaria">{{ s.email || 'Sin email' }}</span>
                      </div>
                    </div>
                  </td>
                  <td class="mono">{{ s.cedula }}</td>
                  <td class="mono">{{ s.telefono || '—' }}</td>
                  <td>{{ s.fechaIngreso | date: 'mediumDate' }}</td>
                  <td><app-chip-estado [valor]="s.estado" /></td>
                </tr>
              }
            </tbody>
          } @else if (socios.isLoading()) {
            <tbody appEsqueleto [columnas]="5"></tbody>
          }
        </table>
        @if (socios.hasValue() && !socios.value().content.length) {
          <app-vacio [icono]="icono.socios" titulo="No hay socios con este filtro"
                     mensaje="Cambia el filtro de estado o registra un socio nuevo." />
        }
      </div>
      @if (socios.hasValue()) {
        <app-paginador [pagina]="socios.value().page.number" [paginas]="socios.value().page.totalPages"
                       [total]="socios.value().page.totalElements" [tamano]="socios.value().page.size" (cambio)="pagina.set($event)" />
      }
    </section>
  `,
  styles: `.relleno { padding: var(--esp-4) var(--esp-4) 0; }`,
})
export class SociosLista {
  private api = inject(SociosApi);
  private router = inject(Router);
  protected puedeOperar = inject(Sesion).puedeOperar;
  protected icono = Icono;
  protected opciones: { valor: EstadoSocio | ''; etiqueta: string }[] = [
    { valor: '', etiqueta: 'Todos' }, { valor: 'ACTIVO', etiqueta: 'Activos' }, { valor: 'INACTIVO', etiqueta: 'Inactivos' },
  ];
  protected estado = signal<EstadoSocio | ''>('');
  protected pagina = signal(0);
  protected cedula = '';
  private errorBusqueda = signal<ErrorApi | null>(null);

  protected socios = rxResource({
    params: () => ({ pagina: this.pagina(), estado: this.estado() }),
    stream: ({ params }) => this.api.listar(params.pagina, params.estado),
  });

  protected error = computed(() => this.errorBusqueda() ?? (this.socios.error() ? leerError(this.socios.error()) : null));

  filtrar(estado: EstadoSocio | '') {
    this.estado.set(estado);
    this.pagina.set(0);
  }

  buscarCedula() {
    const c = this.cedula.trim();
    this.errorBusqueda.set(null);
    if (!c) return;
    this.api.porCedula(c).subscribe({
      next: (s) => this.router.navigate(['/socios', s.id]),
      error: (e) => this.errorBusqueda.set(leerError(e)),
    });
  }
}
