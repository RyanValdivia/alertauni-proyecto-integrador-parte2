"""Renderiza fragmentos de codigo y logs como imagenes (evidencia)."""
import subprocess
from PIL import Image, ImageDraw, ImageFont

ROOT = r"C:\Users\LENOVO\Documents\workspace\unsa\IDNP\teo\parte2\AlertaUNI\app\src\main"
J = ROOT + r"\java\com\erns\alertauni"
FONT = ImageFont.truetype(r"C:\Windows\Fonts\consola.ttf", 20)
BOLD = ImageFont.truetype(r"C:\Windows\Fonts\consolab.ttf", 20)
BG, FG, TITLE = (30, 30, 30), (212, 212, 212), (86, 156, 214)
KW = ("class ", "fun ", "val ", "return ", "override ", "import ", "package ", "object ", "if ", "private ")


def render(title, path, start, end, out, highlight=()):
    lines = open(path, encoding="utf-8").read().splitlines()[start - 1:end]
    w = max(len(l) for l in lines) * 12 + 120
    h = (len(lines) + 3) * 28 + 20
    im = Image.new("RGB", (max(w, 900), h), BG)
    d = ImageDraw.Draw(im)
    d.text((20, 14), title, font=BOLD, fill=TITLE)
    for i, l in enumerate(lines):
        y = 56 + i * 28
        n = start + i
        if n in highlight:
            d.rectangle([0, y - 2, im.width, y + 26], fill=(55, 55, 25))
        d.text((16, y), f"{n:>3}", font=FONT, fill=(110, 110, 110))
        color = (106, 153, 85) if l.strip().startswith(("//", "/*", "*")) else FG
        d.text((70, y), l, font=FONT, fill=color)
    im.save(out)


def render_text(title, text, out):
    lines = text.splitlines()
    im = Image.new("RGB", (max(max(len(l) for l in lines) * 12 + 60, 900), (len(lines) + 3) * 28 + 20), BG)
    d = ImageDraw.Draw(im)
    d.text((20, 14), title, font=BOLD, fill=TITLE)
    for i, l in enumerate(lines):
        c = (244, 135, 113) if " W " in l or " E " in l else FG
        d.text((20, 56 + i * 28), l, font=FONT, fill=c)
    im.save(out)


render("work/SyncNotificationsWorker.kt  (Op. 2: sincronizacion)", J + r"\work\SyncNotificationsWorker.kt", 12, 40, "code_1_SyncNotificationsWorker.png")
render("work/RegisterFcmTokenWorker.kt  (Op. 4: token FCM con reintento)", J + r"\work\RegisterFcmTokenWorker.kt", 12, 47, "code_2_RegisterFcmTokenWorker.png")
render("work/BackgroundWork.kt  (restricciones, periodicidad y backoff)", J + r"\work\BackgroundWork.kt", 12, 53, "code_3_BackgroundWork.png")
render("AlertUniApp.kt  (WorkManager + Hilt, programacion al iniciar)", J + r"\AlertUniApp.kt", 9, 24, "code_4_AlertUniApp.png")

log = open("/tmp/x.txt".replace("/tmp/x.txt", r"C:\Users\LENOVO\AppData\Local\Temp\x.txt"), encoding="utf-8", errors="ignore").read() if False else ""
