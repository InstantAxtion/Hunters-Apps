"""Local browser preview and APK downloads from the packaged Android build."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import mimetypes

ROOT = Path(__file__).resolve().parent
APK = ROOT / "downloads/Hunters-Everything-App.apk"


class Catalog(BaseHTTPRequestHandler):
    def do_GET(self):
        name = self.path.split("?")[0].removeprefix("/") or "index.html"
        try:
            if name == "downloads/Hunters-Everything-App.apk":
                data = APK.read_bytes()
            elif name in {"index.html", "style.css", "app.js", "icons.js", "DMSans.ttf", "summit.webp", "OFL.txt"}:
                data = (ROOT / "app/assets" / name).read_bytes()
            else:
                return self.send_error(404)
        except (KeyError, FileNotFoundError):
            return self.send_error(404, "Build the APK first")
        self.send_response(200)
        self.send_header("Content-Type", mimetypes.guess_type(name)[0] or "application/octet-stream")
        if name.endswith(".apk"):
            self.send_header("Content-Disposition", f'attachment; filename="{Path(name).name}"')
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(data)


if __name__ == "__main__":
    ThreadingHTTPServer(("127.0.0.1", 8080), Catalog).serve_forever()
