import os
import sys

sys.path.insert(0, os.path.dirname(__file__))

from roadfile import Way, write_file, read_file, parse_maxspeed, CELL_E6  # noqa: E402


def _way(lons, lats, **kw):
    d = dict(cls=3, oneway=False, lanes=3, maxspeed=60, name="Avenida Uno",
             turn_lanes="left|through|through;right")
    d.update(kw)
    return Way(lon=lons, lat=lats, **d)


def test_roundtrip(tmp_path):
    # Way A within one cell; way B crosses from cell x=-7066 into x=-7065.
    a = _way([-70660000 + 100, -70660000 + 900], [-33450000 + 100, -33450000 + 200])
    b = _way([-70650000 - 500, -70650000 + 500], [-33450000 + 300, -33450000 + 300],
             cls=1, oneway=True, lanes=0, maxspeed=0, name="", turn_lanes="")
    path = tmp_path / "t.bin"
    write_file(str(path), [a, b])
    cells = read_file(str(path))
    cy = -33450000 // CELL_E6
    left, right = cells[(-70660000 // CELL_E6, cy)], cells[(-70650000 // CELL_E6, cy)]
    names_left = sorted(w.name for w in left)
    assert names_left == ["", "Avenida Uno"]
    bl = [w for w in left if w.cls == 1][0]
    br = [w for w in right if w.cls == 1][0]
    for w in (bl, br):
        assert w.oneway is True and w.lanes == 0 and w.maxspeed == 0 and w.turn_lanes == ""
    got_a = [w for w in left if w.cls == 3][0]
    assert got_a.lon == a.lon and got_a.lat == a.lat
    assert got_a.turn_lanes == "left|through|through;right" and got_a.maxspeed == 60 and got_a.lanes == 3


def test_parse_maxspeed():
    assert parse_maxspeed("60") == 60
    assert parse_maxspeed("CL:urban") == 50
    assert parse_maxspeed("CL:rural") == 100
    assert parse_maxspeed("CL:motorway") == 120
    assert parse_maxspeed("60 mph") == 97
    assert parse_maxspeed("signals") == 0
    assert parse_maxspeed("") == 0


def test_long_segment_split(tmp_path):
    # 0.05 degrees in one segment: delta 50000 > i16 range; must still roundtrip.
    w = _way([-70655000, -70655000], [-33455000, -33405000])
    path = tmp_path / "t.bin"
    write_file(str(path), [w])
    cells = read_file(str(path))
    pts = set()
    for ways in cells.values():
        for x in ways:
            for i in range(len(x.lon) - 1):
                assert abs(x.lon[i + 1] - x.lon[i]) <= 32767
                assert abs(x.lat[i + 1] - x.lat[i]) <= 32767
            pts.update(zip(x.lon, x.lat))
    assert (-70655000, -33455000) in pts and (-70655000, -33405000) in pts


OSM_XML = """<?xml version='1.0' encoding='UTF-8'?>
<osm version="0.6">
 <node id="1" lat="-33.4501" lon="-70.6601"/>
 <node id="2" lat="-33.4502" lon="-70.6609"/>
 <node id="3" lat="-33.4503" lon="-70.6608"/>
 <way id="10"><nd ref="1"/><nd ref="2"/>
  <tag k="highway" v="primary"/><tag k="name" v="Alameda"/><tag k="lanes" v="4"/>
  <tag k="turn:lanes" v="left|through|through|right"/><tag k="maxspeed" v="CL:urban"/><tag k="oneway" v="yes"/>
 </way>
 <way id="11"><nd ref="2"/><nd ref="3"/><tag k="highway" v="footway"/></way>
</osm>
"""


def test_build_from_osm(tmp_path):
    from build_roads import build
    src = tmp_path / "in.osm"
    src.write_text(OSM_XML)
    out = tmp_path / "out.bin"
    build(str(src), str(out))
    ways = [w for ws in read_file(str(out)).values() for w in ws]
    assert len(ways) == 1  # footway descartado
    w = ways[0]
    assert (w.cls, w.name, w.lanes, w.maxspeed, w.oneway) == (3, "Alameda", 4, 50, True)
    assert w.turn_lanes == "left|through|through|right"
    assert (w.lon[0], w.lat[0]) == (-70660100, -33450100)


TWO_WAY_XML = """<?xml version='1.0' encoding='UTF-8'?>
<osm version="0.6">
 <node id="1" lat="-33.4501" lon="-70.6601"/>
 <node id="2" lat="-33.4501" lon="-70.6609"/>
 <node id="3" lat="-33.4505" lon="-70.6601"/>
 <node id="4" lat="-33.4505" lon="-70.6609"/>
 <way id="20"><nd ref="1"/><nd ref="2"/>
  <tag k="highway" v="secondary"/><tag k="name" v="Doble"/><tag k="lanes" v="4"/>
  <tag k="lanes:forward" v="3"/><tag k="turn:lanes:forward" v="left|through|through"/>
  <tag k="turn:lanes:backward" v="through|right"/>
 </way>
 <way id="21"><nd ref="3"/><nd ref="4"/><tag k="highway" v="residential"/><tag k="name" v="Simple"/><tag k="lanes" v="2"/></way>
</osm>
"""


def test_two_way_lanes_split_by_direction(tmp_path):
    from build_roads import build
    src = tmp_path / "in.osm"
    src.write_text(TWO_WAY_XML)
    out = tmp_path / "out.bin"
    build(str(src), str(out))
    ways = [w for ws in read_file(str(out)).values() for w in ws]
    doble = [w for w in ways if w.name == "Doble"]
    assert len(doble) == 2 and all(w.oneway for w in doble)
    fwd = [w for w in doble if w.lon[0] == -70660100][0]
    back = [w for w in doble if w.lon[0] == -70660900][0]
    assert (fwd.lanes, fwd.turn_lanes, fwd.draw) == (3, "left|through|through", True)
    assert (back.lanes, back.turn_lanes, back.draw) == (1, "through|right", False)
    simple = [w for w in ways if w.name == "Simple"]
    assert len(simple) == 2 and [w.lanes for w in simple] == [1, 1]
    assert sorted(w.draw for w in simple) == [False, True]
