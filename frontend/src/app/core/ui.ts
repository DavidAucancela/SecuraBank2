import { Component, input, output } from '@angular/core';
import { ErrorApi } from './errores';

@Component({
  selector: 'app-error',
  template: `@if (error(); as e) {
    <div class="alerta error" role="alert">
      <p>{{ e.mensaje }}</p>
      @if (campos(e).length) {
        <ul>@for (c of campos(e); track c[0]) { <li><b>{{ c[0] }}</b>: {{ c[1] }}</li> }</ul>
      }
    </div>
  }`,
})
export class ErrorComponent {
  error = input<ErrorApi | null>(null);
  campos(e: ErrorApi) { return Object.entries(e.campos); }
}

@Component({
  selector: 'app-estado',
  template: `<span class="estado" [class]="'estado ' + valor().toLowerCase()">{{ valor() }}</span>`,
})
export class EstadoComponent {
  valor = input.required<string>();
}

@Component({
  selector: 'app-paginador',
  template: `@if (total() > 1) {
    <nav class="paginador">
      <button type="button" [disabled]="pagina() === 0" (click)="ir(pagina() - 1)">Anterior</button>
      <span>Página {{ pagina() + 1 }} de {{ total() }}</span>
      <button type="button" [disabled]="pagina() + 1 >= total()" (click)="ir(pagina() + 1)">Siguiente</button>
    </nav>
  }`,
})
export class PaginadorComponent {
  pagina = input.required<number>();
  total = input.required<number>();
  cambio = output<number>();
  ir(p: number) { this.cambio.emit(p); }
}
