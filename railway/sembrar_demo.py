#!/usr/bin/env python3
"""Siembra datos de prueba en un despliegue (por la API pública del gateway): dos asesores demo, ocho socios con cuenta y
créditos en todos los estados. Es idempotente: si ya hay socios, no hace nada.

Uso:  python3 railway/sembrar_demo.py https://<dominio>

Lee la contraseña temporal del administrador de railway/.secretos y guarda las contraseñas definitivas de las cuentas que
crea en railway/.demo-usuarios.<destino> (un archivo por destino, solo lectura del propietario). No imprime contraseñas.
"""
import json, os, secrets, stat, sys, urllib.error, urllib.request

RAIZ = os.path.dirname(os.path.abspath(__file__))
PALABRAS = ["cedro", "lago", "brisa", "trigo", "nube", "faro", "roble", "mirlo", "cobre", "musgo", "ladera", "arrayan"]


def base():
    if len(sys.argv) != 2 or not sys.argv[1].startswith("http"):
        sys.exit(__doc__)
    return sys.argv[1].rstrip("/")


BASE = base()
# Un archivo de contraseñas por destino: sembrar una copia local no debe pisar las del despliegue (y al revés)
ARCHIVO = os.path.join(RAIZ, ".demo-usuarios." + "".join(c if c.isalnum() else "-" for c in BASE.split("//", 1)[-1]))


def llamar(metodo, ruta, token=None, cuerpo=None, esperar=(200, 201, 204)):
    req = urllib.request.Request(BASE + ruta, method=metodo, data=None if cuerpo is None else json.dumps(cuerpo).encode())
    req.add_header("Content-Type", "application/json")
    req.add_header("X-Requested-With", "XMLHttpRequest")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            datos = r.read()
            return r.status, (json.loads(datos) if datos else None)
    except urllib.error.HTTPError as e:
        datos = e.read()
        try:
            cuerpo_error = json.loads(datos) if datos else None
        except ValueError:
            cuerpo_error = None
        if e.code in esperar:
            return e.code, cuerpo_error
        detalle = (cuerpo_error or {}).get("detail") or (cuerpo_error or {}).get("title") or ""
        sys.exit(f"{metodo} {ruta} → {e.code} {detalle}")


def leer_guardadas():
    if not os.path.exists(ARCHIVO):
        return {}
    with open(ARCHIVO) as f:
        return dict(l.rstrip("\n").split("=", 1) for l in f if "=" in l)


def guardar(usuario, contrasena):
    guardadas = leer_guardadas()
    guardadas[usuario] = contrasena
    fd = os.open(ARCHIVO, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, stat.S_IRUSR | stat.S_IWUSR)
    with os.fdopen(fd, "w") as f:
        f.writelines(f"{u}={c}\n" for u, c in guardadas.items())


def frase():
    return " ".join(secrets.choice(PALABRAS) for _ in range(4)) + f" {secrets.randbelow(90) + 10}"


def ingresar(usuario, inicial=None):
    """Devuelve el token. Si la contraseña es temporal, la cambia por una generada y la guarda."""
    guardada = leer_guardadas().get(usuario)
    for intento in filter(None, [guardada, inicial]):
        estado, r = llamar("POST", "/api/auth/login", cuerpo={"usuario": usuario, "contrasena": intento}, esperar=(200, 401))
        if estado != 200:
            continue
        if r["usuario"]["debeCambiarContrasena"]:
            nueva = frase()
            _, c = llamar("PUT", "/api/auth/contrasena", r["accessToken"], {"actual": intento, "nueva": nueva})
            guardar(usuario, nueva)
            return c["accessToken"]
        return r["accessToken"]
    sys.exit(f"No se pudo ingresar como {usuario}: ni la contraseña guardada ni la inicial sirven")


def secreto_inicial():
    with open(os.path.join(RAIZ, ".secretos")) as f:
        return dict(l.rstrip("\n").split("=", 1) for l in f if "=" in l)["ADMIN_CONTRASENA_INICIAL"]


def asegurar_usuario(admin, usuario, nombre):
    _, lista = llamar("GET", f"/api/usuarios?texto={usuario}", admin)
    if any(u["usuario"] == usuario for u in lista["content"]):
        return ingresar(usuario)
    _, nuevo = llamar("POST", "/api/usuarios", admin, {"usuario": usuario, "nombre": nombre, "roles": ["ASESOR"]})
    return ingresar(usuario, nuevo["contrasenaTemporal"])


def cedula(n):
    """Cédula ecuatoriana válida (provincia 17, tercer dígito < 6) derivada del número de socio."""
    d = [1, 7, n % 6] + [(n * 7 + i * 3) % 10 for i in range(6)]
    suma = sum((v - 9 if v > 9 else v) for v in (x * (2 if i % 2 == 0 else 1) for i, x in enumerate(d)))
    return "".join(map(str, d)) + str((10 - suma % 10) % 10)


# nombre, apellidos, ingresos mensuales, saldo inicial, correo
SOCIOS = [
    ("Mariana", "Torres Villacís", 2400, 1800), ("Luis Fernando", "Carrillo Andrade", 3100, 2500),
    ("Rosa Elena", "Paredes Mora", 1900, 1200), ("Jorge", "Almeida Quishpe", 2800, 2200),
    ("Gabriela", "Cevallos Rueda", 3500, 3000), ("Andrés", "Vinueza Salazar", 2200, 1600),
    ("Carmen", "Yánez Ordóñez", 1500, 400), ("Patricio", "Naranjo Guerrón", 4200, 3500),
]


def main():
    admin = ingresar("admin", secreto_inicial())
    _, existentes = llamar("GET", "/api/socios?size=1", admin)
    if existentes["page"]["totalElements"] > 0:
        print("Ya hay socios: no se siembra nada.")
        return
    asesora = asegurar_usuario(admin, "asesora.demo", "Asesora Demo")
    supervisor = asegurar_usuario(admin, "supervisor.demo", "Supervisor Demo")

    _, productos = llamar("GET", "/api/productos", asesora)
    producto = productos[0]["id"]

    socios = []
    for i, (nombres, apellidos, ingresos, saldo) in enumerate(SOCIOS, start=1):
        _, s = llamar("POST", "/api/socios", asesora, {
            "cedula": cedula(i), "nombres": nombres, "apellidos": apellidos, "ingresosMensuales": ingresos,
            "email": f"{nombres.split()[0].lower()}.{apellidos.split()[0].lower()}@ejemplo.test".replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u"),
            "telefono": f"09{(i * 7654321) % 100000000:08d}"})
        _, c = llamar("POST", "/api/cuentas", asesora, {"socioId": s["id"]})
        llamar("POST", f"/api/cuentas/{c['id']}/depositos", asesora, {"transaccionId": f"DEMO-DEP-{i}", "monto": saldo, "descripcion": "Saldo inicial"})
        socios.append((s["id"], c["id"]))

    def solicitar(quien, n, monto, plazo=12):
        sid, cid = socios[n - 1]
        _, c = llamar("POST", "/api/creditos", quien, {"socioId": sid, "cuentaId": cid, "productoId": producto, "monto": monto, "plazoMeses": plazo, "metodo": "FRANCES"})
        return c["id"]

    desembolsados = []
    for n, monto, pagos in [(1, 1500, 2), (2, 2000, 1), (3, 1200, 0)]:
        cid = solicitar(asesora, n, monto)
        llamar("PATCH", f"/api/creditos/{cid}/aprobar", supervisor)     # otra persona aprueba: cuatro ojos
        llamar("PATCH", f"/api/creditos/{cid}/desembolsar", admin)
        for k in range(pagos):
            llamar("POST", f"/api/creditos/{cid}/pagos", asesora, {"transaccionId": f"DEMO-PAGO-{cid}-{k + 1}"})
        desembolsados.append(cid)

    aprobado = solicitar(asesora, 4, 1800)
    llamar("PATCH", f"/api/creditos/{aprobado}/aprobar", supervisor)

    solicitar(asesora, 5, 2500)       # espera aprobación de otra persona (la asesora no puede aprobar la suya)
    solicitar(supervisor, 6, 1600)    # idem, pero solicitada por el supervisor

    rechazado = solicitar(asesora, 7, 3000)
    llamar("PATCH", f"/api/creditos/{rechazado}/rechazar", supervisor, {"motivo": "La cuota supera la capacidad de pago declarada"})

    print(f"Sembrados {len(SOCIOS)} socios con cuenta, {len(desembolsados)} créditos desembolsados, 1 aprobado, 2 por aprobar y 1 rechazado.")
    print("Las contraseñas de admin, asesora.demo y supervisor.demo están en railway/.demo-usuarios.*")


if __name__ == "__main__":
    main()
