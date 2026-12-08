"""Genera chile-roads.bin desde un extracto OSM (.pbf u .osm).

Uso: python build_roads.py chile-latest.osm.pbf chile-roads.bin
"""
import sys

import osmium

from roadfile import CLASSES, Way, parse_maxspeed, write_file


def _int(s):
    try:
        return max(0, min(int(str(s).split(";")[0].strip()), 255))
    except ValueError:
        return 0


class _Handler(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.ways = []

    def way(self, w):
        cls = CLASSES.get(w.tags.get("highway", ""))
        if not cls:
            return
        lon, lat = [], []
        for n in w.nodes:
            if not n.location.valid():
                return
            lon.append(round(n.location.lon * 1e6))
            lat.append(round(n.location.lat * 1e6))
        if len(lon) < 2:
            return
        t = w.tags
        oneway_tag = t.get("oneway", "")
        if oneway_tag == "-1":
            lon.reverse(); lat.reverse()
        oneway = oneway_tag in ("yes", "1", "-1", "true") or t.get("junction") == "roundabout" or cls == 1
        name = t.get("name", "")
        maxspeed = parse_maxspeed(t.get("maxspeed", ""))
        lanes = _int(t.get("lanes", ""))
        if oneway:
            self.ways.append(Way(cls, True, lanes, maxspeed, name,
                                 t.get("turn:lanes", t.get("turn:lanes:forward", "")), lon, lat))
            return
        has_lane_data = lanes or any(k in t for k in ("lanes:forward", "lanes:backward",
                                                        "turn:lanes:forward", "turn:lanes:backward"))
        if not has_lane_data:
            self.ways.append(Way(cls, False, 0, maxspeed, name, "", lon, lat))
            return
        # Doble sentido con datos de pistas: una copia por sentido, cada una con sus pistas.
        fwd = _int(t.get("lanes:forward", ""))
        back = _int(t.get("lanes:backward", ""))
        if lanes and fwd and not back:
            back = max(lanes - fwd, 0)
        if lanes and back and not fwd:
            fwd = max(lanes - back, 0)
        if not fwd and not back and lanes:
            fwd = back = max(lanes // 2, 1)
        ms_f = parse_maxspeed(t.get("maxspeed:forward", "")) or maxspeed
        ms_b = parse_maxspeed(t.get("maxspeed:backward", "")) or maxspeed
        self.ways.append(Way(cls, True, fwd, ms_f, name, t.get("turn:lanes:forward", ""), lon, lat))
        self.ways.append(Way(cls, True, back, ms_b, name, t.get("turn:lanes:backward", ""),
                             lon[::-1], lat[::-1], draw=False))

def build(src, dst):
    h = _Handler()
    h.apply_file(src, locations=True, idx="flex_mem")
    write_file(dst, h.ways)
    return len(h.ways)


if __name__ == "__main__":
    print("vias:", build(sys.argv[1], sys.argv[2]))
