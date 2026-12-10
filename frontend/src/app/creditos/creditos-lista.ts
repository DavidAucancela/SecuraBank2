import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { IconoSvg } from '../ui/icono';
import { CreditosApi } from '../core/api';
import { leerError } from '../core/errores';
import { EstadoCredito } from '../core/modelos';
import { Boton, ChipEstado, Encabezado, ErrorComponent, Esqueleto, Icono, MontoPipe, Paginador, Vacio } from '../ui';

@Component({
  imports: [RouterLink, DatePipe, IconoSvg, Boton, ChipEstado, Encabezado, ErrorComponent, Esqueleto, MontoPipe, Paginador, Vacio],
  template: `
    <app-encabezado titulo="Créditos" subtitulo="Solicitudes, aprobaciones, desembolsos y cartera vigente.">
      <a appBoton acciones routerLink="/creditos/nuevo">
        <svg [appIcono]="icono.agregar" size="18"></svg>Solicitar crédito
      </a>
    </app-encabezado>

    <section class="tarjeta">
      <div class="filtros">
        <div class="segmentado" role="radiogroup" aria-label="Filtrar por estado">
          @for (o of opciones; track o.valor) {
            <button type="button" role="radio" [attr.aria-checked]="estado() === o.valor" (click)="filtrar(o.valor)">{{ o.etiqueta }}</button>
          }
        </div>
      </div>
      @if (error(); as e) { <div style="padding: var(--esp-4) var(--esp-4) 0"><app-error [error]="e" /></div> }
      <div class="tabla-contenedor">
        <table class="tabla">
          <caption class="sr-only">Listado de créditos</caption>
          <thead>
            <tr>
              <th scope="col">Crédito</th><th scope="col">Socio</th><th scope="col">Producto</th><th scope="col" class="num">Monto</th>
              <th scope="col" class="num">Cuota</th><th scope="col">Reglas</th><th scope="col">Solicitud</th><th scope="col">Estado</th>
            </tr>
          </thead>
          @if (creditos.hasValue()) {
            <tbody>
              @for (c of creditos.value().content; track c.id) {
                <tr>
                  <td><a [routerLink]="['/creditos', c.id]">#{{ c.id }}</a></td>
                  <td><a [routerLink]="['/socios', c.socioId]" class="texto-suave">Socio {{ c.socioId }}</a></td>
                  <td>{{ c.producto }} <span class="texto-tenue">· {{ c.plazoMeses }} m</span></td>
                  <td class="num">{{ c.monto | monto }}</td>
                  <td class="num">{{ c.cuotaMaxima | monto }}</td>
                  <td>
                    <span class="regla" [class.ok]="c.cumpleReglas">
                      <svg [appIcono]="c.cumpleReglas ? icono.exito : icono.error" size="15"></svg>
                      {{ c.cumpleReglas ? 'Cumple' : 'No cumple' }}
                    </span>
                  </td>
                  <td>{{ c.fechaSolicitud | date: 'mediumDate' }}</td>
                  <td><app-chip-estado [valor]="c.estado" /></td>
                </tr>
              }
            </tbody>
          } @else if (creditos.isLoading()) {
            <tbody appEsqueleto [columnas]="8"></tbody>
          }
        </table>
        @if (creditos.hasValue() && !creditos.value().content.length) {
          <app-vacio [icono]="icono.credito" titulo="No hay créditos con este filtro" mensaje="Cambia el filtro o registra una solicitud nueva." />
        }
      </div>
      @if (creditos.hasValue()) {
        <app-paginador [pagina]="creditos.value().page.number" [paginas]="creditos.value().page.totalPages"
                       [total]="creditos.value().page.totalElements" [tamano]="creditos.value().page.size" (cambio)="pagina.set($event)" />
      }
    </section>
  `,
  styles: `
    .regla { display: inline-flex; align-items: center; gap: 6px; color: var(--peligro-texto); font-size: var(--texto-sm); font-weight: var(--peso-medio); }
    .regla.ok { color: var(--exito-texto); }
  `,
})
export class CreditosLista {
  private api = inject(CreditosApi);
  protected icono = Icono;
  protected opciones: { valor: EstadoCredito | ''; etiqueta: string }[] = [
    { valor: '', etiqueta: 'Todos' }, { valor: 'SOLICITADO', etiqueta: 'Por decidir' }, { valor: 'APROBADO', etiqueta: 'Aprobados' },
    { valor: 'DESEMBOLSADO', etiqueta: 'Vigentes' }, { valor: 'CANCELADO', etiqueta: 'Cancelados' }, { valor: 'RECHAZADO', etiqueta: 'Rechazados' },
  ];
  protected estado = signal<EstadoCredito | ''>('');
  protected pagina = signal(0);
  protected creditos = rxResource({
    params: () => ({ pagina: this.pagina(), estado: this.estado() }),
    stream: ({ params }) => this.api.listar(params.pagina, null, params.estado),
  });
  protected error = computed(() => (this.creditos.error() ? leerError(this.creditos.error()) : null));

  filtrar(e: EstadoCredito | '') { this.estado.set(e); this.pagina.set(0); }
}
