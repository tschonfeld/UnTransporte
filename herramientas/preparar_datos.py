"""
Convierte uno o más GTFS (.zip) en app/src/main/assets/lineas.txt, el archivo que lee la app.

Uso (desde la carpeta UnTransporte):
    python herramientas/preparar_datos.py colectivos-gtfs.zip subte-gtfs-zip.zip trenes-gtfs.zip

Formato de salida, una línea por registro, separado por ';':
    S;lat;lon;nombre                          (parada; su número es el orden de aparición, desde 0)
    D;lat,lon,dlat,dlon,...                   (forma: dibujo del recorrido por las calles, en 1/100000 de grado,
                                               el primer punto entero y los demás como diferencia con el anterior)
    P;tipo;linea;destino;p1,p2,...;m1,m2,...;f  (recorrido: paradas en orden, minutos desde la primera y su forma)
    F;tipo;AAAAMMDD                           (fecha de los datos de ese medio, para mostrarla en la app)
"""
import csv
import io
import sys
import zipfile
from pathlib import Path

TIPOS = {"0": "tranvia", "1": "subte", "2": "tren", "3": "colectivo"}
SALIDA = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "lineas.txt"


def leer(z, nombre):
    """Lee un .txt del GTFS aunque esté dentro de una subcarpeta del zip."""
    nombre = next(n for n in z.namelist() if n == nombre or n.endswith("/" + nombre))
    with z.open(nombre) as f:
        yield from csv.DictReader(io.TextIOWrapper(f, encoding="utf-8-sig"))


def segundos(t):
    t = (t or "").strip()
    if not t:
        return None
    h, m, s = t.split(":")
    return int(h) * 3600 + int(m) * 60 + int(s)


def limpio(s):
    return (s or "").replace(";", ",").replace("\n", " ").strip()


def interpolar(tiempos):
    """Completa horarios vacíos linealmente entre los conocidos."""
    conocidos = [i for i, t in enumerate(tiempos) if t is not None]
    if len(conocidos) < 2:
        return None
    for a, b in zip(conocidos, conocidos[1:]):
        for i in range(a + 1, b):
            tiempos[i] = tiempos[a] + (tiempos[b] - tiempos[a]) * (i - a) / (b - a)
    primero, ultimo = conocidos[0], conocidos[-1]
    return tiempos[primero:ultimo + 1], primero, ultimo


def fecha_datos(z):
    """Desde cuándo valen los datos: feed_info.txt o, si no está, el inicio más reciente de calendar.txt."""
    for archivo, campo in (("feed_info.txt", "feed_start_date"), ("calendar.txt", "start_date"),
                           ("calendar_dates.txt", "date")):
        try:
            fechas = [f[campo].strip() for f in leer(z, archivo) if (f.get(campo) or "").strip()]
        except (StopIteration, RuntimeError, KeyError):
            continue
        if fechas:
            return max(fechas)
    return None


def procesar(ruta_zip, n, paradas, recorridos, formas, fechas):
    z = zipfile.ZipFile(ruta_zip)
    if not any(n.endswith("routes.txt") for n in z.namelist()):  # GTFS dentro de otro zip (con o sin extensión)
        for interno in z.namelist():
            datos = io.BytesIO(z.read(interno))
            if zipfile.is_zipfile(datos):
                z = zipfile.ZipFile(datos)
                break
    lineas = {}
    for r in leer(z, "routes.txt"):
        tipo = TIPOS.get(r.get("route_type", "3").strip(), "colectivo")
        nombre = limpio(r.get("route_short_name")) or limpio(r.get("route_long_name"))
        lineas[r["route_id"]] = (tipo, nombre)
    viajes = {t["trip_id"]: (t["route_id"], t.get("direction_id", ""), limpio(t.get("trip_headsign")),
                             (t.get("shape_id") or "").strip())
              for t in leer(z, "trips.txt")}
    for s in leer(z, "stops.txt"):
        if s.get("location_type", "0") not in ("", "0"):
            continue  # estaciones "madre", entradas, etc.
        paradas[f"{n}:{s['stop_id']}"] = (float(s["stop_lat"]), float(s["stop_lon"]), limpio(s.get("stop_name")))

    # Agrupa stop_times por viaje. Un recorrido = secuencia distinta de paradas por línea y sentido.
    filas = {}
    for st in leer(z, "stop_times.txt"):
        filas.setdefault(st["trip_id"], []).append(
            (int(st["stop_sequence"]), st["stop_id"], segundos(st.get("arrival_time")) or segundos(st.get("departure_time"))))
    vistos, pedidas = set(), set()
    for trip_id, fs in filas.items():
        if trip_id not in viajes:
            continue
        route_id, sentido, destino, forma = viajes[trip_id]
        fs.sort()
        ids = [f"{n}:{f[1]}" for f in fs]
        if any(i not in paradas for i in ids) or len(ids) < 2:
            continue
        clave = (route_id, sentido, tuple(ids))
        if clave in vistos:
            continue
        vistos.add(clave)
        res = interpolar([f[2] for f in fs])
        if res is None:
            continue
        tiempos, a, b = res
        ids = ids[a:b + 1]
        minutos = [round((t - tiempos[0]) / 60) for t in tiempos]
        tipo, nombre = lineas.get(route_id, ("colectivo", route_id))
        recorridos.append((tipo, nombre, destino, ids, minutos, f"{n}:{forma}" if forma else ""))
        if forma:
            pedidas.add(forma)
    tipos = [t for t, _ in lineas.values()]
    fecha = fecha_datos(z)
    if tipos and fecha:
        fechas[max(set(tipos), key=tipos.count)] = fecha
    print(f"{ruta_zip}: {len(vistos)} recorridos, datos del {fecha}")
    try:
        leer_formas(z, n, pedidas, formas)
    except Exception as e:  # sin formas igual se puede usar el GTFS
        print(f"  AVISO: no pude leer las formas: {e!r}")


def simplificar(pts, tol=0.00003):
    """Douglas-Peucker sin recursión: saca puntos que se apartan menos de ~3 m de la recta."""
    if len(pts) < 3:
        return pts
    queda = [False] * len(pts)
    queda[0] = queda[-1] = True
    pila = [(0, len(pts) - 1)]
    while pila:
        a, b = pila.pop()
        (y1, x1), (y2, x2) = pts[a], pts[b]
        dy, dx = y2 - y1, x2 - x1
        largo = (dx * dx + dy * dy) ** 0.5 or 1e-12
        peor, cual = 0, -1
        for i in range(a + 1, b):
            y, x = pts[i]
            d = abs(dy * (x - x1) - dx * (y - y1)) / largo
            if d > peor:
                peor, cual = d, i
        if peor > tol:
            queda[cual] = True
            pila += [(a, cual), (cual, b)]
    return [p for p, q in zip(pts, queda) if q]


def leer_formas(z, n, pedidas, formas):
    """Lee shapes.txt (si el GTFS lo trae) solo para las formas que usan los recorridos."""
    if not pedidas or not any(x.endswith("shapes.txt") for x in z.namelist()):
        print("  (sin shapes.txt: los recorridos se dibujan uniendo paradas)")
        return
    puntos = {}
    for s in leer(z, "shapes.txt"):
        sid = s["shape_id"].strip()
        if sid in pedidas:
            puntos.setdefault(sid, []).append(
                (int(float(s["shape_pt_sequence"])), float(s["shape_pt_lat"]), float(s["shape_pt_lon"])))
    for sid, ps in puntos.items():
        ps.sort()
        enteros = [(round(lat * 1e5), round(lon * 1e5)) for _, lat, lon in ps]
        enteros = simplificar([(a / 1e5, b / 1e5) for a, b in enteros])
        enteros = [(round(a * 1e5), round(b * 1e5)) for a, b in enteros]
        valores, antes = [], (0, 0)
        for a, b in enteros:
            valores += [a - antes[0], b - antes[1]]
            antes = (a, b)
        formas[f"{n}:{sid}"] = ",".join(map(str, valores))
    print(f"  {len(puntos)} formas")


def main(zips):
    if not zips:
        sys.exit(__doc__)
    paradas, recorridos, formas, fechas = {}, [], {}, {}
    for n, ruta in enumerate(zips):
        try:
            procesar(ruta, n, paradas, recorridos, formas, fechas)
        except Exception as e:  # un GTFS roto no debe impedir usar los demás
            print(f"AVISO: no pude leer {ruta}: {e!r}")
    if not recorridos:
        sys.exit("No se pudo leer ningún recorrido.")
    usadas = {i for r in recorridos for i in r[3]}
    indice = {}
    SALIDA.parent.mkdir(parents=True, exist_ok=True)
    with open(SALIDA, "w", encoding="utf-8", newline="\n") as f:
        for tipo, fecha in fechas.items():
            f.write(f"F;{tipo};{fecha}\n")
        for pid, (lat, lon, nombre) in paradas.items():
            if pid in usadas:
                indice[pid] = len(indice)
                f.write(f"S;{lat:.5f};{lon:.5f};{nombre}\n")
        nforma = {}
        for _, _, _, _, _, fid in recorridos:
            if fid in formas and fid not in nforma:
                nforma[fid] = len(nforma)
                f.write(f"D;{formas[fid]}\n")
        for tipo, nombre, destino, ids, minutos, fid in recorridos:
            f.write(f"P;{tipo};{nombre};{destino};{','.join(str(indice[i]) for i in ids)};"
                    f"{','.join(map(str, minutos))};{nforma.get(fid, '')}\n")
    print(f"Listo: {len(indice)} paradas, {len(recorridos)} recorridos, {len(nforma)} formas -> {SALIDA}")


if __name__ == "__main__":
    main(sys.argv[1:])
