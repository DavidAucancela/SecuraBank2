/** Solo rutas internas: evita que ?volver= se use para redirigir a otro sitio. */
export function rutaSegura(volver: string | null | undefined): string {
  return volver && volver.startsWith('/') && !volver.startsWith('//') && !volver.startsWith('/\\') ? volver : '/';
}
