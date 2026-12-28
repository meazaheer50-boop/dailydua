"""Reads one of the two poster forms (BODY) and updates dua/poster.json. What happened goes to MESSAGE for the reply."""
import datetime as dt, io, json, os, re, sys, urllib.request
from pathlib import Path

DUA = Path("dua")
TODAY = (dt.datetime.now(dt.timezone.utc) + dt.timedelta(hours=4)).date()  # Mauritius
MONTHS = ["jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"]
PHOTO = re.compile(r"https://github\.com/user-attachments/(?:assets|files)/[A-Za-z0-9._/-]+")


class Problem(Exception):
    pass


def fields(body):
    out = {}
    for part in re.split(r"^### ", body.replace("\r", ""), flags=re.M)[1:]:
        name, _, value = part.partition("\n")
        value = value.strip()
        out[name.strip()] = "" if value == "_No response_" else value
    return out


def day(text, what):
    s = text.strip().lower().rstrip(".")
    if s in ("today", "now"):
        return TODAY
    if s == "tomorrow":
        return TODAY + dt.timedelta(days=1)
    try:
        if m := re.fullmatch(r"(\d{4})-(\d{1,2})-(\d{1,2})", s):
            return dt.date(int(m[1]), int(m[2]), int(m[3]))
        if m := re.fullmatch(r"(\d{1,2})\s*[/.\- ]\s*(\d{1,2})\s*[/.\- ]\s*(\d{2}|\d{4})", s):
            return dt.date(int(m[3]) + (2000 if len(m[3]) == 2 else 0), int(m[2]), int(m[1]))
        if (m := re.fullmatch(r"(\d{1,2})\s+([a-z]{3})[a-z]*\.?(?:\s+(\d{4}))?", s)) and m[2] in MONTHS:
            d = dt.date(int(m[3] or TODAY.year), MONTHS.index(m[2]) + 1, int(m[1]))
            return d.replace(year=d.year + 1) if not m[3] and d < TODAY else d
    except ValueError:
        pass
    raise Problem(f"I could not read the {what}: \u201c{text[:40]}\u201d. Write it like 31/12/2026.")


def span(a, b):
    if b < a:
        raise Problem("The last day is before the first day.")
    if b < TODAY:
        raise Problem("The last day is already over.")
    return a.isoformat(), b.isoformat()


def shrink(data):
    from PIL import Image, ImageOps
    try:
        im = ImageOps.exif_transpose(Image.open(io.BytesIO(data)))
        im.load()
    except Exception:
        raise Problem("I could not open that file as a photo. Use a JPG or PNG.")
    if im.mode in ("RGBA", "LA", "P"):
        im = im.convert("RGBA")
        flat = Image.new("RGB", im.size, "white")
        flat.paste(im, mask=im.getchannel("A"))
        im = flat
    im = im.convert("RGB")
    im.thumbnail((1440, 2560))
    out = io.BytesIO()
    im.save(out, "JPEG", quality=88, optimize=True)  # saved fresh, so place and camera details are gone
    return out.getvalue(), im.size


def fetch(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "tamam-poster"}), timeout=60) as r:
        data = r.read(25_000_001)
    if len(data) > 25_000_000:
        raise Problem("That photo is too big. Use one under 25 MB.")
    return data


def nice(iso):
    d = dt.date.fromisoformat(iso)
    return f"{d.day} {MONTHS[d.month - 1].capitalize()} {d.year}"


def run(body, number, get=fetch):
    f, file = fields(body), DUA / "poster.json"
    now = json.loads(file.read_text())
    if "Photo" in f:
        a, b = span(day(f["First day"], "first day"), day(f["Last day"], "last day"))
        link = PHOTO.search(f["Photo"])
        if not link:
            raise Problem("There is no photo in the form. Add it, wait until \u201cUploading\u201d is gone, then submit.")
        data, size = shrink(get(link[0]))
        name = f"poster-{number}.jpg"
        for old in DUA.glob("poster-*.jpg"):
            if re.fullmatch(r"poster-\d+\.jpg", old.name):
                old.unlink()
        (DUA / name).write_bytes(data)
        now = {"id": f"p{number}", "picture": name, "text": " ".join(f["What the poster says"].split())[:200], "from": a, "until": b}
        said = f"Your poster is in the app from {nice(a)} to {nice(b)}. Everyone on version 1.7 or newer sees it once. ({size[0]} x {size[1]}, {len(data) // 1024} KB)"
    elif f.get("What do you want to do?") == "Remove the poster":
        now = {"id": "", "picture": "", "text": "", "from": "2026-01-01", "until": "2026-01-01"}
        said = "The poster is removed. Nobody new will see it."
    elif f.get("What do you want to do?") == "Change the dates":
        if not now["id"]:
            raise Problem("There is no poster in the app right now.")
        first = f.get("First day", ""); last = f.get("Last day", "")
        now["from"], now["until"] = span(day(first or now["from"], "first day"), day(last or now["until"], "last day"))
        said = f"The poster now shows from {nice(now['from'])} to {nice(now['until'])}. People who already closed it will not see it again."
    else:
        raise Problem("I do not know this form.")
    file.write_text(json.dumps(now, indent=1, ensure_ascii=False) + "\n")
    return said


if __name__ == "__main__":
    ok = True
    try:
        said = run(os.environ["BODY"], int(os.environ["NUMBER"]))
    except Problem as e:
        said, ok = f"Nothing changed. {e}", False
    Path(os.environ["MESSAGE"]).write_text(said)
    with open(os.environ["GITHUB_OUTPUT"], "a") as o:
        o.write(f"ok={'yes' if ok else 'no'}\n")
