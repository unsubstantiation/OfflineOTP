#!/usr/bin/env python3
"""Regenerate branding from the approved artwork (requires Pillow).

Run from any directory: python scripts/branding/generate_icons.py
Adaptive artwork is inset into a reflected forest bleed so launcher masks and
motion do not crop the lock. SVG files embed raster art; they are not vectors.

`--check` writes nothing: it verifies that the committed banner SVG's embedded bitmap is
pixel-identical to the master this script would embed, that the SVG's declared geometry and
labels match the layout the PNG banner is built with, and that the banner PNG agrees with the
fastlane listing copy. The SVG and the PNG are two halves of one asset maintained by this
script; the check is what lets CI refuse to let them drift (tenth-pass audit, finding 8).
"""
import argparse
import base64
import hashlib
import io
from pathlib import Path
import re

from PIL import Image, ImageChops, ImageDraw, ImageOps

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / 'design/forest-lock-no-circle.png'
DENSITIES = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}
# The banner's stable halves: where the art goes, how big the canvas is, what the text says.
BANNER_CANVAS = ('1024', '500')
BANNER_IMAGE = ('60', '123', '254', '254')
BANNER_LABELS = ['OfflineOTP', 'Offline two-factor', 'authentication for Android']


def save(image, path, size):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.resize((size, size), Image.Resampling.LANCZOS).save(path)


def embedded(image):
    output = io.BytesIO()
    image.save(output, format='PNG')
    return 'data:image/png;base64,' + base64.b64encode(output.getvalue()).decode()


def approved_art():
    """The approved master exactly as this script composites it: the source over an opaque forest base."""
    art = Image.open(SOURCE).convert('RGBA')
    # Supply an opaque forest-colored base beneath the source's rounded corners.
    base = Image.new('RGBA', art.size, '#101A14')
    base.alpha_composite(art)
    return base.convert('RGB')


def svg_image_bytes():
    svg = (ROOT / 'assets/feature_graphic.svg').read_text(encoding='utf-8')
    match = re.search(r'href="data:image/png;base64,([A-Za-z0-9+/=\n]+)"', svg)
    if match is None:
        raise SystemExit('assets/feature_graphic.svg carries no embedded PNG image')
    return svg, base64.b64decode(match.group(1))


def check():
    failures = []

    def fail(message):
        failures.append(message)
        print(f'FAIL {message}')

    svg, embedded_bytes = svg_image_bytes()
    art = approved_art()

    carrier = io.BytesIO(embedded_bytes)
    try:
        embedded_art = Image.open(carrier).convert('RGB')
    except Exception as error:
        fail(f'embedded bitmap does not decode: {error}')
        embedded_art = None
    if embedded_art is not None:
        if embedded_art.size != art.size or ImageChops.difference(embedded_art, art).getbbox() is not None:
            fail('embedded bitmap is not the approved master this script composites; '
                 'run scripts/branding/generate_icons.py')
        else:
            print('OK embedded bitmap is the approved master')

    root = re.search(r'<svg[^>]*width="(\d+)"[^>]*height="(\d+)"', svg)
    if root is None or root.groups() != BANNER_CANVAS:
        fail(f'SVG canvas is not {BANNER_CANVAS[0]}x{BANNER_CANVAS[1]}')
    else:
        print('OK SVG canvas 1024x500')
    image = re.search(r'<image[^>]*x="(\d+)"[^>]*y="(\d+)"[^>]*width="(\d+)"[^>]*height="(\d+)"', svg)
    if image is None or image.groups() != BANNER_IMAGE:
        fail(f'SVG image placement is not {BANNER_IMAGE}')
    else:
        print('OK SVG image placement 60,123 254x254')
    labels = re.findall(r'<text[^>]*>([^<]+)</text>', svg)
    if labels != BANNER_LABELS:
        fail(f'SVG labels {labels} do not match {BANNER_LABELS}')
    else:
        print('OK SVG labels')
    if 'open source' in ' '.join(labels).lower():
        fail('SVG labels mislabel the license as open source')

    png_bytes = (ROOT / 'assets/feature_graphic.png').read_bytes()
    with Image.open(io.BytesIO(png_bytes)) as picture:
        if picture.size != (1024, 500):
            fail(f'feature_graphic.png is {picture.size}, expected 1024x500')
        elif picture.mode != 'RGB':
            fail(f'feature_graphic.png mode is {picture.mode}, expected RGB')
        else:
            print('OK feature_graphic.png 1024x500 RGB')
    fastlane = (ROOT / 'fastlane/metadata/android/en-US/images/featureGraphic.png').read_bytes()
    if hashlib.sha256(png_bytes).digest() != hashlib.sha256(fastlane).digest():
        fail('feature_graphic.png and the fastlane featureGraphic.png differ')
    else:
        print('OK fastlane featureGraphic.png byte-equal')

    if failures:
        raise SystemExit(f'{len(failures)} check(s) failed')
    print('generate_icons.py --check: OK')
    return 0


def main():
    art = approved_art()
    # logo_legacy.svg (embedded master) feeds Android mipmaps, the desktop icns and the iOS AppIcon;
    # there is deliberately no 96px raster copy anymore (tenth-pass audit: it had no consumer).
    for path, size in [('assets/logo.png', 256),
                       ('fastlane/metadata/android/en-US/images/icon.png', 512)]:
        save(art, ROOT / path, size)

    # Desktop uses the same artwork both as a Swing classpath resource and in jpackage.
    # Windows needs an ICO with multiple resolutions; Linux jpackage accepts the PNG.
    desktop_icon = ROOT / 'desktop/src/main/resources/offlineotp.png'
    save(art, desktop_icon, 256)
    ico = ROOT / 'desktop/packaging/offlineotp.ico'
    ico.parent.mkdir(parents=True, exist_ok=True)
    art.resize((256, 256), Image.Resampling.LANCZOS).save(
        ico, format='ICO', sizes=[(size, size) for size in (16, 24, 32, 48, 64, 128, 256)])

    # 108dp canvas: the approved image occupies the central 72dp. Reflected
    # forest continues to the edges; only the OS launcher supplies a mask.
    tile = art.resize((288, 288), Image.Resampling.LANCZOS)
    adaptive = Image.new('RGB', (432, 432))
    for x in (-216, 72, 360):
        for y in (-216, 72, 360):
            patch = tile
            if x != 72:
                patch = ImageOps.mirror(patch)
            if y != 72:
                patch = ImageOps.flip(patch)
            adaptive.paste(patch, (x, y))

    # The debug source set intentionally carries no launcher artwork: it overlays main, which
    # already has all of it. Write web icons and densities to main only; anything else here would
    # silently re-ship duplicated resources in every debug build (ninth-pass audit, finding 8).
    for variant in ('main',):
        folder = ROOT / f'app/src/{variant}'
        save(art, folder / 'ic_launcher-web.png', 512)
        for density, size in DENSITIES.items():
            for name in ('ic_launcher', 'ic_launcher_round'):
                image = art.convert('RGBA')
                if name.endswith('_round'):
                    mask = Image.new('L', image.size)
                    ImageDraw.Draw(mask).ellipse((0, 0, image.width-1, image.height-1), fill=255)
                    image.putalpha(mask)
                save(image, folder / f'res/mipmap-{density}/{name}.png', size)
        # Replace the old vector resource, rather than leaving duplicate names.
        vector = folder / 'res/drawable/ic_launcher_foreground.xml'
        vector.unlink(missing_ok=True)
        save(adaptive, folder / 'res/drawable-nodpi/ic_launcher_foreground.png', 432)
        (folder / 'res/values/ic_launcher_background.xml').write_text(
            '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
            '    <color name="ic_launcher_background">#101A14</color>\n</resources>\n')

    for name, image in [('logo_legacy', art), ('logo_adaptive_foreground', adaptive)]:
        (ROOT / f'assets/{name}.svg').write_text(
            '<svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" viewBox="0 0 108 108">\n'
            f'  <image width="108" height="108" href="{embedded(image)}"/>\n</svg>\n')

    # Preserve banner typography and layout while replacing its old logo.
    banner_path = ROOT / 'assets/feature_graphic.png'
    banner = Image.open(banner_path).convert('RGB')
    ImageDraw.Draw(banner).rectangle((0, 0, 335, 499), fill='white')
    banner.paste(art.resize((254, 254), Image.Resampling.LANCZOS), (60, 123))
    banner.save(banner_path)
    banner.save(ROOT / 'fastlane/metadata/android/en-US/images/featureGraphic.png')
    svg_path = ROOT / 'assets/feature_graphic.svg'
    svg = svg_path.read_text()
    svg = re.sub(r'  <g\b.*?</g>',
                 f'  <image x="60" y="123" width="254" height="254" href="{embedded(art)}"/>',
                 svg, flags=re.S)
    # Subsequent runs refresh the embedded image as well.
    svg = re.sub(r'  <image[^>]+/>',
                 f'  <image x="60" y="123" width="254" height="254" href="{embedded(art)}"/>', svg)
    svg_path.write_text(svg)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument('--check', action='store_true',
                        help='verify the committed banner SVG/PNG agree with the approved master; writes nothing')
    args = parser.parse_args()
    raise SystemExit(check() if args.check else main())
