"""Offline importer for Lawnicons. Pass an extracted source tree and an output folder."""
import argparse
import json
import re
import shutil
import xml.etree.ElementTree as ET
from pathlib import Path

PAINT = set('fill stroke stroke-width stroke-linejoin stroke-linecap stroke-miterlimit stroke-dasharray stroke-dashoffset paint-order fill-rule'.split())
GEOMETRY = dict(path=['d'], circle='cx cy r'.split(), ellipse='cx cy rx ry'.split(),
                rect='x y width height rx ry'.split())


def glyph(file):
    root = ET.parse(file).getroot()
    box = root.get('viewBox', '0 0 ' + root.get('width', '') + ' ' + root.get('height', ''))
    x, y, width, height = map(float, box.split())
    if x or y or width != height or not 0 < width <= 10000:
        raise ValueError(f'Unsupported viewport in {file}')
    shapes = []

    def walk(node, inherited):
        tag = node.tag.split('}')[-1]
        attrs = dict(node.attrib)
        for declaration in attrs.pop('style', '').split(';'):
            if declaration.strip():
                key, value = declaration.split(':', 1)
                attrs[key.strip()] = value.strip()
        paint = {**inherited, **{k: attrs.pop(k) for k in PAINT.intersection(attrs)}}
        if tag == 'defs' and not len(node):
            return
        for key in ['id', 'clip-rule', '{http://www.w3.org/XML/1998/namespace}space']:
            attrs.pop(key, None)
        for key, default in [('opacity', '1'), ('stroke-opacity', '1'), ('display', 'inline')]:
            if attrs.get(key) == default:
                del attrs[key]
        if node is root and tag == 'svg':
            for key in ('width', 'height', 'version', 'viewBox'):
                attrs.pop(key, None)
        elif tag in GEOMETRY and not len(node):
            geometry = {k: attrs.pop(k) for k in GEOMETRY[tag] + ['transform'] if k in attrs}
            shapes.append(dict(tag=tag, attrs={**geometry, **paint}))
        elif tag != 'g':
            raise ValueError(f'Unsupported element {tag} in {file}')
        if attrs:
            raise ValueError(f'Unsupported properties {attrs} in {file}')
        for child in node:
            walk(child, paint)

    walk(root, {'stroke': 'none', 'fill': 'black'})
    if not shapes:
        raise ValueError(f'Empty icon {file}')
    return dict(size=width, shapes=shapes)


def mappings(file, glyphs):
    components, calendars, rejected = {}, {}, []
    for node in ET.parse(file).getroot():
        raw = node.get('component', '')
        match = re.fullmatch(r'ComponentInfo\{([^/{}]+)/([^/{}]+)\}', raw)
        if not match:
            rejected.append(raw)
            continue
        package, activity = match.groups()
        key = package + '/' + (package if activity.startswith('.') else '') + activity
        if node.tag == 'calendar':
            prefix = node.attrib['prefix']
            if not all(prefix + str(day) in glyphs for day in range(1, 32)):
                raise ValueError(f'Incomplete calendar {prefix}')
            calendars[key] = prefix
        elif node.tag == 'item':
            name = node.attrib['drawable']
            if name not in glyphs:
                raise ValueError(f'Missing {name}')
            choices = components.setdefault(key, [])
            if name not in choices:
                choices.append(name)
    return dict(components=components, calendars=calendars, rejected=rejected)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    source, output = args.source.resolve(), args.output.resolve()
    glyphs = {p.stem: glyph(p) for p in sorted((source / 'svgs').glob('*.svg'))}
    if not glyphs:
        parser.error('Missing svgs/*.svg')
    index = mappings(source / 'app/assets/appfilter.xml', glyphs)
    output.mkdir(parents=True, exist_ok=True)
    for name, data in [('glyphs', glyphs), ('mappings', index)]:
        (output / (name + '.json')).write_text(json.dumps(data, separators=(',', ':'), sort_keys=True))
    for name in ['LICENSE', 'NOTICE']:
        if (source / name).exists():
            shutil.copyfile(source / name, output / name)
    (output / 'SOURCE.txt').write_text(
        'Lawnicons by Lawnchair and contributors, Apache-2.0\n'
        'https://github.com/LawnchairLauncher/lawnicons\nSource directory: ' + source.name +
        '\nModified by Alloy: SVG primitives flattened to JSON, component names normalized.\n')
    print(len(glyphs), 'glyphs,', len(index['components']), 'components,',
          len(index['calendars']), 'calendar rules,', len(index['rejected']), 'rejected rows')


if __name__ == '__main__':
    main()
