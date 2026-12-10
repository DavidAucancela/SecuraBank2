import { Component, computed, input, numberAttribute } from '@angular/core';
import type { IconNode } from 'lucide';

type Atributos = Record<string, string | number | undefined>;

/**
 * Icono SVG a partir de los datos de Lucide (ISC). Solo entran al bundle los iconos importados en iconos.ts.
 * <svg [appIcono]="icono.socios" size="18"></svg>
 * Decorativo por defecto (aria-hidden); con `titulo` pasa a ser una imagen con nombre accesible.
 */
@Component({
  selector: 'svg[appIcono]',
  template: `
    @if (titulo()) { <svg:title>{{ titulo() }}</svg:title> }
    @for (n of nodos(); track $index) {
      @let a = n[1];
      @switch (n[0]) {
        @case ('path') { <svg:path [attr.d]="a['d']" /> }
        @case ('circle') { <svg:circle [attr.cx]="a['cx']" [attr.cy]="a['cy']" [attr.r]="a['r']" /> }
        @case ('rect') { <svg:rect [attr.x]="a['x']" [attr.y]="a['y']" [attr.width]="a['width']" [attr.height]="a['height']" [attr.rx]="a['rx']" [attr.ry]="a['ry']" /> }
        @case ('line') { <svg:line [attr.x1]="a['x1']" [attr.y1]="a['y1']" [attr.x2]="a['x2']" [attr.y2]="a['y2']" /> }
        @case ('polyline') { <svg:polyline [attr.points]="a['points']" /> }
        @case ('polygon') { <svg:polygon [attr.points]="a['points']" /> }
        @case ('ellipse') { <svg:ellipse [attr.cx]="a['cx']" [attr.cy]="a['cy']" [attr.rx]="a['rx']" [attr.ry]="a['ry']" /> }
      }
    }
  `,
  host: {
    xmlns: 'http://www.w3.org/2000/svg',
    viewBox: '0 0 24 24',
    fill: 'none',
    stroke: 'currentColor',
    'stroke-linecap': 'round',
    'stroke-linejoin': 'round',
    focusable: 'false',
    '[attr.width]': 'size()',
    '[attr.height]': 'size()',
    '[attr.stroke-width]': 'grosor()',
    '[attr.aria-hidden]': 'titulo() ? null : "true"',
    '[attr.role]': 'titulo() ? "img" : null',
  },
  styles: `:host { flex-shrink: 0; display: inline-block; vertical-align: middle; }`,
})
export class IconoSvg {
  appIcono = input.required<IconNode>();
  size = input(20, { transform: numberAttribute });
  grosor = input(2, { transform: numberAttribute });
  titulo = input<string>();
  protected nodos = computed(() => this.appIcono() as unknown as [string, Atributos][]);
}
