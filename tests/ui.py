"""Run from the checkout after building the release candidate."""
import hashlib
import sys
import threading
from pathlib import Path
from zipfile import ZipFile
from playwright.sync_api import sync_playwright
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import serve

serve.APK = serve.ROOT / "build/Hunters-All-in-One-App.apk"
server = serve.ThreadingHTTPServer(("127.0.0.1", 0), serve.Catalog)
threading.Thread(target=server.serve_forever, daemon=True).start()
url = f"http://127.0.0.1:{server.server_port}/"
with sync_playwright() as p:
    browser = p.chromium.launch(executable_path="/usr/bin/chromium")
    errors = []
    for width in (320, 390, 740, 960, 1360):
        page = browser.new_page(viewport={"width": width, "height": 860})
        page.on("pageerror", lambda err: errors.append(err))
        page.goto(url)
        page.evaluate("document.fonts.ready")
        assert page.locator("article").count() == 2
        assert page.locator("#count").inner_text() == "2"
        assert page.locator("article .art").count() == 2
        assert page.locator("#brand-mark .symbol").count() == 1
        assert "Account Security" not in page.locator("body").inner_text()
        assert page.evaluate("document.body.scrollWidth <= innerWidth")
        page.get_by_label("Next featured app").click()
        assert page.locator("h1").inner_text() == "WIMPD"
        page.get_by_label("Previous featured app").click()
        page.get_by_label("Search apps").fill("bills")
        assert page.locator("article h3").all_inner_texts() == ["WIMPD"]
        page.get_by_label("Search apps").fill("game")
        page.get_by_text("Clear search").click()
        page.get_by_label("Sort apps").select_option("size")
        assert page.locator("article h3").first.inner_text() == "WIMPD"
        page.get_by_label("Search apps").fill("security")
        assert page.locator("article").count() == 0
        page.get_by_text("Clear search").click()
        if width == 390:
            for name in ("Drift Player", "WIMPD", "Hunters All in One App"):
                if name == "Hunters All in One App":
                    page.get_by_text("Updates", exact=True).click()
                with page.expect_download() as download:
                    page.get_by_role("button", name=f"Download {name}").first.click()
                data = download.value.path().read_bytes()
                filename = download.value.suggested_filename
                if name == "Hunters All in One App":
                    assert filename == "Hunters-All-in-One-App.apk"
                with ZipFile(serve.APK) as z:
                    target = serve.APK.read_bytes() if name == "Hunters All in One App" else z.read(f"assets/downloads/{filename}")
                assert data == target
                print("Verified download", filename, hashlib.sha256(data).hexdigest())
        page.close()
    page = browser.new_page(viewport={"width": 390, "height": 840})
    page.on("pageerror", lambda err: errors.append(err))
    page.add_init_script("""window.checks = 0; window.Hunters = {
        state: () => JSON.stringify({apps:{
            player:{installed:'2.10'}, bills:{installed:'1.0.0', update:true},
            hunters:{installed:'1.0.4',update:true,version:'1.0.5'},
            vault: window.checks ? {downloadable:true,version:'1.0.99',size:8650000} : {installed:'1.0.0',downloadable:false}
        }}),
        select: id => window.selected=id, check: () => { window.checks++; refresh(); }
    }""")
    page.goto(url)
    assert page.locator("#featured h1").inner_text() == "WIMPD"
    assert page.locator("article h3").all_inner_texts() == ["WIMPD", "Drift Player"]
    page.get_by_label("Open Drift Player").first.click()
    assert page.evaluate("window.selected") == "player"
    assert "Account Security" not in page.locator("#cards").inner_text()
    page.locator("nav button").last.click()
    assert "Account Security" not in page.locator("#updates").inner_text()
    assert "v1.0.4 → v1.0.5" in page.locator("#updates").inner_text()
    assert "Connect GitHub" not in page.locator("body").inner_text()
    assert page.evaluate("window.checks") == 0
    page.get_by_role("button", name="Check now", exact=True).click()
    assert page.evaluate("window.checks") == 1
    manager = "Hunters All in One App"
    update_names = page.locator("#updates .title h3")
    assert update_names.all_inner_texts() == [manager, "WIMPD", "Drift Player", "Account Security"]
    page.get_by_label("Download Account Security").click()
    assert page.evaluate("window.selected") == "vault"
    page.locator("nav button").first.click()
    assert page.locator("article").count() == 3
    assert page.locator("#count").inner_text() == "3"
    assert page.get_by_label("Download Account Security").is_visible()
    cards = page.locator("article h3")
    for order in ("name", "size", "default"):
        page.get_by_label("Sort apps").select_option(order)
        assert cards.all_inner_texts() == ["WIMPD", "Drift Player", "Account Security"]
    page.get_by_label("Search apps").fill("a")
    assert cards.all_inner_texts() == ["WIMPD", "Drift Player", "Account Security"]
    page.get_by_label("Search apps").fill("")
    page.locator("nav button").last.click()
    for name, key in (("WIMPD","bills"),("Hunters All in One App","hunters")):
        page.get_by_role("button", name="Update " + name, exact=True).click()
        assert page.evaluate("window.selected") == key
    page.get_by_label("Settings").click()
    assert "token" not in page.locator("dialog").inner_text().lower()
    assert page.get_by_role("checkbox").count() == 0
    assert page.evaluate("window.checks") == 1
    page.get_by_label("Close").click()
    # Model a fresh Android snapshot after WIMPD updates and Drift Player is removed.
    page.evaluate("""() => {
        window.Hunters.state = () => JSON.stringify({apps:{
            hunters:{installed:'1.0.5'}, bills:{installed:'1.1.0'},
            vault:{version:'1.1', installed:'1.0', downloadable:true, update:true}
        }});
        refresh();
    }""")
    assert update_names.all_inner_texts() == ["Account Security", manager, "WIMPD", "Drift Player"]
    page.locator("nav button").first.click()
    assert cards.all_inner_texts() == ["Account Security", "WIMPD", "Drift Player"]
    page.get_by_label("Sort apps").select_option("name")
    assert cards.all_inner_texts() == ["Account Security", "WIMPD", "Drift Player"]
    page.get_by_label("Search apps").fill("media")
    assert cards.all_inner_texts() == ["Drift Player"]
    assert page.evaluate("window.checks") == 1
    assert not errors, errors
    print("Layout, browsing, downloads and update controls passed.")
    browser.close()
server.shutdown()
