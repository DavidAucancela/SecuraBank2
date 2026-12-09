import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { SociosApi } from '../core/api';
import { ErrorApi, leerError } from '../core/errores';
import { EstadoSocio, Pagina, Socio } from '../core/modelos';
import { ErrorComponent, EstadoComponent, PaginadorComponent } from '../core/ui';

@Component({
  imports: [FormsModule, RouterLink, ErrorComponent, EstadoComponent, PaginadorComponent],
  template: `
    <header class="cabecera">
      <h1>Socios</h1>
      <a class="boton" routerLink="/socios/nuevo">Nuevo socio</a>
    </header>
    <div class="filtros">
      <form (ngSubmit)="buscarCedula()">
        <input name="cedula" [(ngModel)]="cedula" placeholder="Buscar por cédula" maxlength="10" />
        <button type="submit">Buscar</button>
      </form>
      <label>Estado
        <select name="estado" [(ngModel)]="estado" (ngModelChange)="cargar(0)">
          <option value="">Todos</option><option value="ACTIVO">Activo</option><option value="INACTIVO">Inactivo</option>
        </select>
      </label>
    </div>
    <app-error [error]="error()" />
    @if (pagina(); as p) {
      <table>
        <thead><tr><th>Cédula</th><th>Apellidos y nombres</th><th>Email</th><th>Ingreso</th><th>Estado</th></tr></thead>
        <tbody>
          @for (s of p.content; track s.id) {
            <tr>
              <td><a [routerLink]="['/socios', s.id]">{{ s.cedula }}</a></td>
              <td>{{ s.apellidos }} {{ s.nombres }}</td>
              <td>{{ s.email }}</td>
              <td>{{ s.fechaIngreso }}</td>
              <td><app-estado [valor]="s.estado" /></td>
            </tr>
          } @empty { <tr><td colspan="5" class="vacio">No hay socios.</td></tr> }
        </tbody>
      </table>
      <app-paginador [pagina]="p.page.number" [total]="p.page.totalPages" (cambio)="cargar($event)" />
    }
  `,
})
export class SociosLista {
  private api = inject(SociosApi);
  private router = inject(Router);
  pagina = signal<Pagina<Socio> | null>(null);
  error = signal<ErrorApi | null>(null);
  estado: EstadoSocio | '' = '';
  cedula = '';

  constructor() { this.cargar(0); }

  cargar(page: number) {
    this.api.listar(page, this.estado).subscribe({
      next: (p) => { this.pagina.set(p); this.error.set(null); },
      error: (e) => this.error.set(leerError(e)),
    });
  }

  buscarCedula() {
    const c = this.cedula.trim();
    if (!c) return this.cargar(0);
    this.api.porCedula(c).subscribe({
      next: (s) => this.router.navigate(['/socios', s.id]),
      error: (e) => this.error.set(leerError(e)),
    });
  }
}
