import { CdkMenu, CdkMenuItem, CdkMenuItemRadio, CdkMenuTrigger } from '@angular/cdk/menu';
import { DOCUMENT } from '@angular/common';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import type { IconNode } from 'lucide';
import { IconoSvg } from '../ui/icono';
import { filter, skip } from 'rxjs';
import { Inactividad } from '../auth/inactividad';
import { Sesion } from '../auth/sesion';
import { Avatar } from '../ui/avatar';
import { AvisosComponent } from '../ui/avisos';
import { Boton } from '../ui/boton';
import { Icono } from '../ui/iconos';
import { PreferenciaTema, Tema } from '../ui/tema';
import { NAVEGACION } from './navegacion';

const CLAVE_COMPACTA = 'securabank.menu-compacto';
const ROLES = { ADMIN: 'Administrador', ASESOR: 'Asesor', INVITADO: 'Invitado' } as const;

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, IconoSvg, CdkMenuTrigger, CdkMenu, CdkMenuItem, CdkMenuItemRadio, AvisosComponent, Boton, Avatar],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
  host: { '(document:keydown.escape)': 'movilAbierta.set(false)' },
})
export class Shell {
  private router = inject(Router);
  private doc = inject(DOCUMENT);
  protected tema = inject(Tema);
  protected icono = Icono;
  protected sesion = inject(Sesion);
  /** Grupos del menú que corresponden a los roles del usuario. */
  protected grupos = computed(() => NAVEGACION.filter((g) => !g.roles || this.sesion.tieneRol(...g.roles)));
  protected rolesTexto = computed(() =>
    (this.sesion.usuario()?.roles ?? []).map((r) => ROLES[r]).join(' · '));
  protected compacta = signal(this.leerCompacta());
  protected movilAbierta = signal(false);
  protected opcionesTema: { valor: PreferenciaTema; etiqueta: string; icono: IconNode }[] = [
    { valor: 'claro', etiqueta: 'Claro', icono: Icono.claro },
    { valor: 'oscuro', etiqueta: 'Oscuro', icono: Icono.oscuro },
    { valor: 'sistema', etiqueta: 'Según el sistema', icono: Icono.sistema },
  ];
  protected iconoTema = computed<IconNode>(() => (this.tema.efectivo() === 'oscuro' ? Icono.oscuro : Icono.claro));

  constructor() {
    // La inactividad solo se vigila dentro de la aplicación (el shell existe solo con sesión)
    const inactividad = inject(Inactividad);
    inactividad.iniciar();
    inject(DestroyRef).onDestroy(() => inactividad.detener());

    // Tras navegar: cierra el menú móvil y lleva el foco al contenido, para que el lector de pantalla
    // anuncie la página nueva en lugar de quedarse en el enlace pulsado.
    this.router.events
      .pipe(filter((e) => e instanceof NavigationEnd), skip(1), takeUntilDestroyed())
      .subscribe(() => {
        this.movilAbierta.set(false);
        this.doc.getElementById('contenido')?.focus({ preventScroll: true });
        this.doc.defaultView?.scrollTo?.({ top: 0 });
      });
  }

  urlActual() {
    return this.router.url;
  }

  salir() {
    void this.sesion.salir();
  }

  alternarCompacta() {
    this.compacta.update((c) => !c);
    try { localStorage.setItem(CLAVE_COMPACTA, String(this.compacta())); } catch { /* sin almacenamiento */ }
  }

  irAlContenido(e: Event) {
    e.preventDefault();
    this.doc.getElementById('contenido')?.focus();
  }

  private leerCompacta() {
    try { return localStorage.getItem(CLAVE_COMPACTA) === 'true'; } catch { return false; }
  }
}
