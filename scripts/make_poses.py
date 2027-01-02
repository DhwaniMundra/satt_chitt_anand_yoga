"""Draws the clips and the icons of the yoga poses in the library (content/curriculum.json).

  tools/media-venv/bin/python scripts/make_poses.py --out DIR                the clips of every item, and contact sheets
  tools/media-venv/bin/python scripts/make_poses.py --out DIR --only tadasana,ujjayi
  tools/media-venv/bin/python scripts/make_poses.py --out DIR --check        only the checks of the body, no drawing
  tools/media-venv/bin/python scripts/make_poses.py --out DIR --sheets       checks and contact sheets of clips already drawn
  tools/media-venv/bin/python scripts/make_poses.py --out DIR --icons        only the icons, into the app's drawables
  tools/media-venv/bin/python scripts/make_poses.py --out DIR --stills       only the coloured stills, into the app's drawables

Needs ffmpeg and Pillow (scripts/setup_media.sh). The poses are in scripts/poses/."""

import argparse
import json
import subprocess
import sys
from multiprocessing import Pool
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

from poses import checks, icons, stills
from poses.clip import FPS, moments
from poses.figure import CREAM, MAT
from poses.icon_set import ICONS
from poses.library import CLIPS
from poses.render import SIZE, Renderer

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "android" / "app" / "src" / "main" / "res"
ICONS_IN, STILLS_IN = RES / "drawable", RES / "drawable-nodpi"
CURRICULUM = ROOT / "content" / "curriculum.json"
CELL = 300
MOSS, INK, PAPER = (63, 91, 69), (43, 42, 38), (255, 252, 246)
ALIKE = 0.78  # two icons that share more of their area than this are hard to tell apart


def encode(renderer: Renderer, path: Path, quality: int = 25) -> None:
    """H.264 that any phone plays, a little coarser if the file would be too large to ship."""
    clip = renderer.clip
    colours = ["-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-color_range", "tv"]
    command = ["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{SIZE}x{SIZE}", "-r", str(FPS), "-i", "-",
               "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-c:v", "libx264", "-preset", "slow",
               "-crf", str(quality), "-tune", "animation", "-profile:v", "main", "-level", "3.1", "-refs", str(checks.REFERENCES), "-bf",
               "2",
               "-pix_fmt", "yuv420p", *colours, "-threads", "1", "-movflags", "+faststart", str(path)]
    process = subprocess.Popen(command, stdin=subprocess.PIPE)
    for k in range(clip.frames):
        process.stdin.write(renderer.frame(k).tobytes())
    process.stdin.close()
    if process.wait():
        raise RuntimeError(f"ffmpeg failed on {clip.key}")
    if path.stat().st_size > checks.LARGEST_FILE:
        encode(renderer, path, quality + 2)


def library_keys() -> list:
    """The items of the library, then the versions made for one sequence."""
    items = [item["key"] for item in json.loads(CURRICULUM.read_text())["library"]]
    return items + [key for key in CLIPS if "__" in key]


def four_stills(clip_key: str, path: Path, work: Path) -> None:
    """Four frames of the finished file side by side: start, entering, hold, leaving."""
    row = Image.new("RGB", (SIZE * 4, SIZE), CREAM)
    for i, t in enumerate(moments(CLIPS[clip_key]).values()):
        t = min(t, CLIPS[clip_key].seconds - 0.1)
        shot = work / f"{clip_key}_{i}.png"
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-ss", f"{t:.3f}", "-i", str(path), "-frames:v", "1", str(shot)], check=True)
        row.paste(Image.open(shot), (SIZE * i, 0))
        shot.unlink()
    row.save(work / f"{clip_key}.png")


def make(job: tuple) -> checks.Report:
    key, out, draw, look = job
    clip = CLIPS[key]
    renderer = Renderer(clip)
    report = checks.check_body(clip, renderer)
    path = out / f"{key}.mp4"
    if draw:
        encode(renderer, path)
    if look:
        four_stills(key, path, out / "work" / "stills")
        checks.check_file(clip, path, report)
    return report


def sheet(keys: list, work: Path, path: Path) -> None:
    """Every clip's four stills, two clips to a row."""
    font = ImageFont.load_default(20)
    width, height = CELL * 4 + 24, CELL + 34
    rows = (len(keys) + 1) // 2
    page = Image.new("RGB", (width * 2, height * rows), (255, 255, 255))
    pen = ImageDraw.Draw(page)
    for n, key in enumerate(keys):
        x, y = (n % 2) * width, (n // 2) * height
        pen.text((x + 6, y + 5), f"{n + 1}  {key}", fill=(43, 42, 38), font=font)
        page.paste(Image.open(work / f"{key}.png").resize((CELL * 4, CELL), Image.LANCZOS), (x, y + 32))
    page.save(path)


def make_icons(out: Path) -> list:
    """Writes every icon, and a sheet that shows each at 32 dp on phones of three densities and larger; returns what is wrong."""
    faults, masks = [], {}
    font = ImageFont.load_default(13)
    columns, width, height = 6, 300, 170
    page = Image.new("RGB", (width * columns, height * ((len(ICONS) + columns - 1) // columns)), CREAM)
    pen = ImageDraw.Draw(page)
    for n, (key, icon) in enumerate(ICONS.items()):
        path = ICONS_IN / f"pose_{key}.xml"
        path.write_text(icons.vector(icons.strokes(icon)))
        x, y = (n % columns) * width, (n // columns) * height
        pen.text((x + 8, y + 6), key, fill=INK, font=font)
        at = x + 8
        for size, colour, ground in ((120, MOSS, CREAM), (84, MOSS, CREAM), (48, INK, PAPER),
                                     (32, MOSS, CREAM)):  # 32 dp at 2.6, 1.5 and 1 pixels to a dp
            page.paste(icons.picture(path, size, colour, ground), (at, y + 32))
            at += size + 4
        reach = icons.extent(path)
        if min(reach[:2]) < 0.4 or max(reach[2:]) > 23.6:
            faults.append(f"{key} reaches {reach} of the 24 dp box")
        masks[key] = icons.picture(path, 32, (0, 0, 0), (255, 255, 255)).convert("L")
    page.save(out / "icons.png")
    faults += [f"{a} and {b} look alike ({share:.0%} shared)" for a, b, share in icons.alike(masks, ALIKE)]
    return faults


def make_stills(out: Path, jobs: int) -> list:
    """Writes the coloured still of every item, the figure of the next class's card, and a sheet of the stills on the app's tile
    at 64 dp, on a phone of 2.6 pixels to a dp and on one of 1; returns what is wrong."""
    keys = ["generic", *library_keys()]
    with Pool(jobs) as pool:
        pictures = pool.map(stills.still, keys, chunksize=1)
    STILLS_IN.mkdir(exist_ok=True)
    stills.seated().save(STILLS_IN / "figure_seated.webp", "WEBP", quality=82, alpha_quality=90, method=6)
    font = ImageFont.load_default(13)
    columns, width, height, faults = 6, 262, 204, []
    page = Image.new("RGB", (width * columns, height * ((len(keys) + columns - 1) // columns)), CREAM)
    pen = ImageDraw.Draw(page)
    for n, (key, drawn) in enumerate(zip(keys, pictures, strict=True)):
        path = STILLS_IN / f"still_{key}.webp"
        drawn.save(path, "WEBP", quality=82, alpha_quality=90, method=6)
        picture = Image.open(path).convert("RGBA")
        left, top, right, bottom = picture.getchannel("A").point(lambda v: 255 if v > 24 else 0).getbbox()
        if picture.size != (stills.SIDE, stills.SIDE) or path.stat().st_size > 8000:
            faults.append(f"{key} is {picture.size}, {path.stat().st_size} bytes")
        if min(left, top, stills.SIDE - right, stills.SIDE - bottom) < stills.PAD - 3:
            faults.append(f"{key} comes too close to its edge")
        if abs(left + right - stills.SIDE) > 6 or abs(top + bottom - stills.SIDE) > 6:
            faults.append(f"{key} is not in the middle")
        x, y = (n % columns) * width, (n // columns) * height
        pen.text((x + 10, y + 8), key, fill=INK, font=font)
        for at, tile in ((x + 10, 168), (x + 186, 64)):
            pen.rounded_rectangle([at, y + 28, at + tile, y + 28 + tile], tile * 0.25, fill=MAT)
            edge = round(tile * 0.07)
            small = picture.resize((tile - 2 * edge, tile - 2 * edge), Image.LANCZOS)
            page.paste(small, (at + edge, y + 28 + edge), small)
    page.save(out / "stills.png")
    return faults


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--only", default="")
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--sheets", action="store_true")
    parser.add_argument("--icons", action="store_true")
    parser.add_argument("--stills", action="store_true")
    parser.add_argument("--beginner", action="store_true", help="only the items of the Beginner sequence")
    parser.add_argument("--jobs", type=int, default=4)
    options = parser.parse_args()
    options.out.mkdir(parents=True, exist_ok=True)
    if options.icons:
        faults = make_icons(options.out)
        print(len(ICONS), "icons", *(f"\nFAULT: {fault}" for fault in faults))
        return 1 if faults else 0
    if options.stills:
        faults = make_stills(options.out, options.jobs)
        sizes = [path.stat().st_size for path in STILLS_IN.glob("still_*.webp")]
        print(f"{len(sizes)} stills, {sum(sizes) / 1000:.0f} KB, the largest {max(sizes) / 1000:.1f} KB",
              *(f"\nFAULT: {fault}" for fault in faults))
        return 1 if faults else 0
    curriculum = json.loads(CURRICULUM.read_text())
    library = library_keys()
    beginner = [item["item"] for item in curriculum["curricula"][0]["items"]]
    asked = beginner if options.beginner else [key for key in options.only.split(",") if key]
    keys = [key for key in asked or library if key in CLIPS]
    work = options.out / "work" / "stills"
    work.mkdir(parents=True, exist_ok=True)
    with Pool(options.jobs) as pool:
        draw, look = not (options.check or options.sheets), not options.check
        reports = pool.map(make, [(key, options.out, draw, look) for key in keys], chunksize=1)
    for report in reports:
        print(f"{report.key:22}", " ".join(f"{k}={v}" for k, v in report.facts.items()))
        for fault in report.faults:
            print(f"{'':22} FAULT: {fault}")
    drawn = {path.stem for path in work.glob("*.png")}
    for name, wanted in (("beginner", beginner), ("all", library), ("pain_management", [key for key in library if "__" in key])):
        if all(key in drawn for key in wanted) and not options.check:
            sheet(wanted, work, options.out / f"{name}.png")
    missing = [key for key in asked or library if key not in CLIPS]
    if missing:
        print("No clip yet:", ", ".join(missing))
    return 1 if missing or any(report.faults for report in reports) else 0


if __name__ == "__main__":
    sys.exit(main())
