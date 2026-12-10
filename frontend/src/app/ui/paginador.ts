import { Component, computed, input, output } from '@angular/core';
import { IconoSvg } from './icono';
import { Boton } from './boton';
import { Icono } from './iconos';

@Component({
  selector: 'app-paginador',
  imports: [Boton, IconoSvg],
  template: `
    <p class="resumen">
      @if (total() > 0) { {{ desde() }}–{{ hasta() }} de {{ total() }} } @else { Sin resultados }
    </p>
    @if (paginas() > 1) {
      <nav class="botones" aria-label="Paginación">
        <button appBoton variante="secundario" tamano="sm" soloIcono type="button" aria-label="Página anterior"
                [disabled]="pagina() === 0" (click)="cambio.emit(pagina() - 1)">
          <svg [appIcono]="icono.anterior" size="16"></svg>
        </button>
        <span class="actual" aria-current="page">Página {{ pagina() + 1 }} de {{ paginas() }}</span>
        <button appBoton variante="secundario" tamano="sm" soloIcono type="button" aria-label="Página siguiente"
                [disabled]="pagina() + 1 >= paginas()" (click)="cambio.emit(pagina() + 1)">
          <svg [appIcono]="icono.siguiente" size="16"></svg>
        </button>
      </nav>
    }
  `,
  styles: `
    :host { display: flex; align-items: center; justify-content: space-between; gap: var(--esp-3); flex-wrap: wrap;
      padding: var(--esp-3) var(--esp-4); border-top: 1px solid var(--borde); }
    .resumen, .actual { color: var(--texto-suave); font-size: var(--texto-sm); font-variant-numeric: tabular-nums; }
    .botones { display: flex; align-items: center; gap: var(--esp-3); }
  `,
})
export class Paginador {
  pagina = input.required<number>();
  paginas = input.required<number>();
  total = input(0);
  tamano = input(20);
  cambio = output<number>();
  protected icono = Icono;
  protected desde = computed(() => this.pagina() * this.tamano() + 1);
  protected hasta = computed(() => Math.min(this.total(), (this.pagina() + 1) * this.tamano()));
}
