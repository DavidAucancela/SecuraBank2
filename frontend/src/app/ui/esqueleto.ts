import { Component, computed, input } from '@angular/core';

/** Filas de carga para una tabla: <tbody appEsqueleto [columnas]="5"></tbody> */
@Component({
  selector: 'tbody[appEsqueleto]',
  template: `
    @for (f of filasArr(); track f) {
      <tr aria-hidden="true">
        @for (c of columnasArr(); track c) {
          <td><span class="esqueleto" [style.width.%]="ancho(f, c)"></span></td>
        }
      </tr>
    }
  `,
  host: { 'aria-busy': 'true' },
})
export class Esqueleto {
  columnas = input(4);
  filas = input(5);
  protected filasArr = computed(() => Array.from({ length: this.filas() }, (_, i) => i));
  protected columnasArr = computed(() => Array.from({ length: this.columnas() }, (_, i) => i));
  /** Anchos variados para que no parezca una rejilla uniforme. */
  protected ancho(f: number, c: number) { return 45 + ((f * 7 + c * 13) % 45); }
}
