"""Compare matching, synthetic-data PNG captures of app content (requires Pillow)."""
import argparse
from pathlib import Path


def compare(reference, candidate, tolerance):
    from PIL import Image, ImageChops
    with Image.open(reference) as left, Image.open(candidate) as right:
        if left.size != right.size:
            raise ValueError(f'viewport mismatch: {left.size} vs {right.size}')
        delta = ImageChops.difference(left.convert('RGB'), right.convert('RGB'))
        red, green, blue = delta.split()
        peak = ImageChops.lighter(red, ImageChops.lighter(green, blue))
        return sum(peak.histogram()[tolerance + 1:]) / (left.width * left.height)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('reference', type=Path)
    parser.add_argument('candidates', nargs='+', type=Path)
    parser.add_argument('--tolerance', type=int, default=12, help='allowed per-channel difference')
    parser.add_argument('--max-fraction', type=float, default=0.01)
    args = parser.parse_args()
    if not 0 <= args.tolerance <= 255 or not 0 <= args.max_fraction <= 1:
        parser.error('tolerance must be 0..255 and max-fraction must be 0..1')
    expected = {p.name for p in args.reference.glob('*.png')}
    if not expected:
        parser.error('no reference PNGs')
    failed = False
    for folder in args.candidates:
        actual = {p.name for p in folder.glob('*.png')}
        for name in sorted(expected ^ actual):
            print(f'{folder}: unmatched capture {name}')
            failed = True
        for name in sorted(expected & actual):
            try:
                fraction = compare(args.reference / name, folder / name, args.tolerance)
            except (ValueError, OSError) as error:
                print(f'{folder / name}: {error}')
                failed = True
                continue
            print(f'{folder / name}: {fraction:.3%} pixels changed')
            failed |= fraction > args.max_fraction
    return int(failed)


if __name__ == '__main__':
    raise SystemExit(main())
