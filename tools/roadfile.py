"""Formato chile-roads.bin (ver docs/superpowers/plans/2026-12-08-panel-auto.md, Task 1)."""
import re
import struct
from dataclasses import dataclass, field

MAGIC = b"PAR1"
VERSION = 1
CELL_E6 = 10000          # 0,01 grados
MAX_STEP = 5000          # densificar: tramos <= 0,005 grados (caben en i16)

CLASSES = {
    "motorway": 1, "motorway_link": 1,
    "trunk": 2, "trunk_link": 2,
    "primary": 3, "primary_link": 3,
    "secondary": 4, "secondary_link": 4,
    "tertiary": 5, "tertiary_link": 5,
    "residential": 6, "unclassified": 6,
    "service": 7, "living_street": 7,
}


@dataclass
class Way:
    cls: int
    oneway: bool
    lanes: int
    maxspeed: int
    name: str
    turn_lanes: str
    lon: list = field(default_factory=list)
    lat: list = field(default_factory=list)
    draw: bool = True   # False: copia en sentido contrario, no se dibuja en el mapa


def parse_maxspeed(s: str) -> int:
    s = (s or "").strip()
    zones = {"CL:urban": 50, "CL:rural": 100, "CL:motorway": 120}
    if s in zones:
        return zones[s]
    m = re.fullmatch(r"(\d+)\s*(mph)?", s)
    if not m:
        return 0
    v = int(m.group(1))
    if m.group(2):
        v = round(v * 1.609344)
    return v if 0 < v < 256 else 0


def _cell(lon, lat):
    return (lon // CELL_E6, lat // CELL_E6)


def _densify(lon, lat):
    out_lon, out_lat = [lon[0]], [lat[0]]
    for i in range(1, len(lon)):
        dx, dy = lon[i] - lon[i - 1], lat[i] - lat[i - 1]
        n = max(1, -(-max(abs(dx), abs(dy)) // MAX_STEP))
        for k in range(1, n + 1):
            out_lon.append(lon[i - 1] + dx * k // n)
            out_lat.append(lat[i - 1] + dy * k // n)
    return out_lon, out_lat


def _split_by_cell(way):
    """Devuelve {celda: [lista de (lon, lat) polilíneas]}; cada segmento va a toda celda que toca."""
    lon, lat = _densify(way.lon, way.lat)
    runs = {}      # celda -> lista de polilíneas
    open_run = {}  # celda -> índice del último punto agregado
    for i in range(len(lon) - 1):
        a, b = _cell(lon[i], lat[i]), _cell(lon[i + 1], lat[i + 1])
        cells = {a, b, (a[0], b[1]), (b[0], a[1])}
        for c in cells:
            if open_run.get(c) == i:
                run = runs[c][-1]
            else:
                run = ([lon[i]], [lat[i]])
                runs.setdefault(c, []).append(run)
            run[0].append(lon[i + 1])
            run[1].append(lat[i + 1])
            open_run[c] = i + 1
    return runs


def _enc_str(s, limit=255):
    b = s.encode("utf-8")[:limit]
    return struct.pack("<B", len(b)) + b


def write_file(path, ways):
    cells = {}
    for w in ways:
        if len(w.lon) < 2:
            continue
        for c, runs in _split_by_cell(w).items():
            for rl, rt in runs:
                cells.setdefault(c, []).append(Way(w.cls, w.oneway, w.lanes, w.maxspeed,
                                                   w.name, w.turn_lanes, rl, rt, w.draw))
    keys = sorted(cells, key=lambda c: (c[1], c[0]))
    blobs = []
    for c in keys:
        ws = cells[c][:65535]
        parts = [struct.pack("<H", len(ws))]
        for w in ws:
            parts.append(struct.pack("<BBBB", w.cls, (1 if w.oneway else 0) | (0 if w.draw else 2), min(w.lanes, 255), w.maxspeed))
            parts.append(_enc_str(w.name))
            parts.append(_enc_str(w.turn_lanes))
            n = min(len(w.lon), 65535)
            parts.append(struct.pack("<Hii", n, w.lon[0], w.lat[0]))
            parts.append(b"".join(struct.pack("<hh", w.lon[i] - w.lon[i - 1], w.lat[i] - w.lat[i - 1])
                                  for i in range(1, n)))
        blobs.append(b"".join(parts))
    header_len = 4 + 2 + 4 + 4 + len(keys) * (4 + 4 + 8 + 4)
    with open(path, "wb") as f:
        f.write(MAGIC + struct.pack("<HiI", VERSION, CELL_E6, len(keys)))
        off = header_len
        for c, blob in zip(keys, blobs):
            f.write(struct.pack("<iiQI", c[0], c[1], off, len(blob)))
            off += len(blob)
        for blob in blobs:
            f.write(blob)


def read_file(path):
    with open(path, "rb") as f:
        data = f.read()
    assert data[:4] == MAGIC
    _, cell, n = struct.unpack_from("<HiI", data, 4)
    pos = 14
    out = {}
    for _ in range(n):
        cx, cy, off, ln = struct.unpack_from("<iiQI", data, pos)
        pos += 20
        p = off
        (nw,) = struct.unpack_from("<H", data, p); p += 2
        ways = []
        for _ in range(nw):
            cls, flags, lanes, ms = struct.unpack_from("<BBBB", data, p); p += 4
            l = data[p]; name = data[p + 1:p + 1 + l].decode("utf-8", "replace"); p += 1 + l
            l = data[p]; turn = data[p + 1:p + 1 + l].decode("ascii", "replace"); p += 1 + l
            npts, x, y = struct.unpack_from("<Hii", data, p); p += 10
            lon, lat = [x], [y]
            for _ in range(npts - 1):
                dx, dy = struct.unpack_from("<hh", data, p); p += 4
                x += dx; y += dy
                lon.append(x); lat.append(y)
            ways.append(Way(cls, bool(flags & 1), lanes, ms, name, turn, lon, lat, not (flags & 2)))
        out[(cx, cy)] = ways
    return out
