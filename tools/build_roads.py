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
        oneway_tag = w.tags.get("oneway", "")
        if oneway_tag == "-1":
            lon.reverse(); lat.reverse()
        oneway = oneway_tag in ("yes", "1", "-1", "true") or w.tags.get("junction") == "roundabout" or cls == 1
        self.ways.append(Way(
            cls=cls, oneway=oneway, lanes=_int(w.tags.get("lanes", "")),
            maxspeed=parse_maxspeed(w.tags.get("maxspeed", "")),
            name=w.tags.get("name", ""),
            turn_lanes=w.tags.get("turn:lanes", w.tags.get("turn:lanes:forward", "")),
            lon=lon, lat=lat))


def build(src, dst):
    h = _Handler()
    h.apply_file(src, locations=True, idx="flex_mem")
    write_file(dst, h.ways)
    return len(h.ways)


if __name__ == "__main__":
    print("vias:", build(sys.argv[1], sys.argv[2]))
