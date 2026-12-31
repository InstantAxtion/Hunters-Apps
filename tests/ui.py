"""Run from the checkout after building the release candidate."""
import hashlib
import sys
import threading
from pathlib import Path
from zipfile import ZipFile
from playwright.sync_api import sync_playwright
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import serve


def action_colors(page, selector):
    return page.locator(selector).evaluate_all("""buttons =>
        Object.fromEntries(buttons.map(b => [b.dataset.app, getComputedStyle(b).color]))""")


serve.APK = serve.ROOT / "build/Hunters-Everything-App.apk"
server = serve.ThreadingHTTPServer(("127.0.0.1", 0), serve.Catalog)
threading.Thread(target=server.serve_forever, daemon=True).start()
url = f"http://127.0.0.1:{server.server_port}/"
with ZipFile(serve.APK) as apk:
    assert {name for name in apk.namelist() if name.endswith(".apk")} == {
        "assets/downloads/DriftPlayer.apk", "assets/downloads/WIMPD.apk"
    }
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
        assert page.locator("#featured-platforms .platform").inner_text() == "Android"
        assert page.locator("article .platform").all_inner_texts() == ["Android", "Android"]
        assert page.locator("article").get_by_role("group", name="Available on Android").count() == 2
        assert page.locator("#brand-mark .symbol").count() == 1
        assert "Account Security" not in page.locator("body").inner_text()
        assert page.evaluate("document.body.scrollWidth <= innerWidth")
        assert page.evaluate("getComputedStyle(document.documentElement).colorScheme") == "dark"
        accents = action_colors(page, "article button[data-app]")
        assert accents["player"] != accents["bills"]
        feature_color = "getComputedStyle(document.querySelector('#featured button')).backgroundColor"
        assert page.evaluate(feature_color) == accents["player"]
        assert "Stremio" in page.locator("#featured p").inner_text()
        page.get_by_label("Search apps").fill("stremio")
        assert page.locator("article h3").all_inner_texts() == ["Drift Player"]
        assert "video player for Stremio" in page.locator("article p").inner_text()
        page.get_by_label("Search apps").clear()
        page.get_by_label("Next featured app").click()
        assert page.locator("h1").inner_text() == "WIMPD"
        assert page.evaluate(feature_color) == accents["bills"]
        page.get_by_label("Previous featured app").click()
        page.get_by_label("Search apps").fill("bills")
        assert page.locator("article h3").all_inner_texts() == ["WIMPD"]
        page.get_by_label("Search apps").fill("game")
        page.get_by_text("Clear search").click()
        page.get_by_label("Sort apps").select_option("size")
        assert page.locator("article h3").first.inner_text() == "WIMPD"
        assert action_colors(page, "article button[data-app]") == accents
        page.get_by_label("Search apps").fill("security")
        assert page.locator("article").count() == 0
        page.get_by_text("Clear search").click()
        if width == 390:
            for name in ("Drift Player", "WIMPD", "Hunters Everything App"):
                if name == "Hunters Everything App":
                    page.get_by_text("Updates", exact=True).click()
                with page.expect_download() as download:
                    page.get_by_role("button", name=f"Download {name}").first.click()
                data = download.value.path().read_bytes()
                filename = download.value.suggested_filename
                if name == "Hunters Everything App":
                    assert filename == "Hunters-Everything-App.apk"
                with ZipFile(serve.APK) as z:
                    target = serve.APK.read_bytes() if name == "Hunters Everything App" else z.read(f"assets/downloads/{filename}")
                assert data == target
                print("Verified download", filename, hashlib.sha256(data).hexdigest())
        page.close()
    page = browser.new_page(viewport={"width": 390, "height": 840})
    page.on("pageerror", lambda err: errors.append(err))
    page.add_init_script("""window.checks = 0; window.Hunters = {
        state: () => JSON.stringify({apps:{
            player:{installed:'2.10'}, bills:{installed:'1.0.0', update:true},
            hunters:{installed:'1.1.2',update:true,version:'1.1.3'},
            vault: window.checks ? {downloadable:true,version:'1.1.99',size:8650000} : {installed:'1.0.0',downloadable:false}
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
    assert "v1.1.2 → v1.1.3" in page.locator("#updates").inner_text()
    assert "Connect GitHub" not in page.locator("body").inner_text()
    assert page.locator("#updates .platform").all_inner_texts() == ["Android"] * 3
    assert page.evaluate("window.checks") == 0
    page.get_by_role("button", name="Check now", exact=True).click()
    assert page.evaluate("window.checks") == 1
    manager = "Hunters Everything App"
    update_names = page.locator("#updates .title h3")
    assert update_names.all_inner_texts() == [manager, "WIMPD", "Drift Player", "Account Security"]
    page.get_by_label("Download Account Security").click()
    assert page.evaluate("window.selected") == "vault"
    page.locator("nav button").first.click()
    assert page.locator("article").count() == 3
    assert page.locator("#count").inner_text() == "3"
    assert page.get_by_label("Download Account Security").is_visible()
    page.get_by_label("Search apps").fill("windows")
    assert page.locator("article h3").all_inner_texts() == ["Account Security"]
    assert page.locator("article .platform").all_inner_texts() == ["Android", "Windows"]
    page.get_by_label("Search apps").fill("")
    cards = page.locator("article h3")
    for order in ("name", "size", "default"):
        page.get_by_label("Sort apps").select_option(order)
        assert cards.all_inner_texts() == ["WIMPD", "Drift Player", "Account Security"]
    page.get_by_label("Search apps").fill("a")
    assert cards.all_inner_texts() == ["WIMPD", "Drift Player", "Account Security"]
    page.get_by_label("Search apps").fill("")
    page.locator("nav button").last.click()
    for name, key in (("WIMPD","bills"),("Hunters Everything App","hunters")):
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
            hunters:{installed:'1.1.0'}, bills:{installed:'1.1.0'},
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
    # Only the timer edition is present. It uses the existing entry and never adds a badge.
    page.get_by_label("Search apps").fill("")
    page.evaluate("""() => {
        window.player = {installed:'1.0', version:'1.0', timerOnly:true, downloadable:false, update:false};
        window.Hunters.state = () => JSON.stringify({apps:{
            player:window.player, hunters:{installed:'1.1.0'}
        }});
        refresh();
    }""")
    timer_status = "Installed · Up to date"
    assert cards.all_inner_texts() == ["Drift Player Timer", "WIMPD"]
    assert page.locator("#featured h1").inner_text() == "Drift Player Timer"
    assert page.get_by_label("Download Drift Player Timer").count() == 0
    page.get_by_label("Search apps").fill("timer")
    assert cards.all_inner_texts() == ["Drift Player Timer"]
    page.get_by_label("Search apps").clear()
    assert page.locator("#featured .meta").inner_text() == timer_status
    assert page.locator("article .meta").first.inner_text() == timer_status
    assert page.get_by_label("Open Drift Player Timer", exact=True).count() == 2
    assert page.locator("#badge").is_hidden()
    for width in (320, 390, 960):
        page.set_viewport_size({"width": width, "height": 840})
        assert page.evaluate("document.body.scrollWidth <= innerWidth")
    page.locator("nav button").last.click()
    page.get_by_role("button", name="Check now").click()
    assert update_names.all_inner_texts() == [manager, "Drift Player Timer", "WIMPD"]
    assert page.locator("#updates").get_by_text(timer_status, exact=True).count() == 1
    assert not page.locator("#badge").is_visible()
    page.get_by_label("Open Drift Player Timer", exact=True).click()
    assert page.evaluate("window.selected") == "player"
    # Installing a managed edition restores updates. Removing both restores Download.
    page.evaluate("window.player = {installed:'2.10', version:'2.11', update:true}; refresh()")
    assert update_names.first.inner_text() == "Drift Player"
    assert page.get_by_label("Update Drift Player", exact=True).is_visible()
    assert "Drift Player Timer" not in page.locator("#updates").inner_text()
    assert page.locator("#badge").inner_text() == "1"
    page.evaluate("window.player = {}; refresh()")
    assert page.get_by_label("Download Drift Player").is_visible()
    assert timer_status not in page.locator("#updates").inner_text()
    # Multiple installed apps can need updates together, including after a failed check.
    page.set_viewport_size({"width": 320, "height": 850})
    page.evaluate("""() => {
        window.apps = {
            player:{installed:'2.10',version:'2.11',update:true},
            bills:{installed:'1.2.1',version:'1.3.0',update:true},
            hunters:{installed:'1.1.0'}
        };
        window.Hunters.state = () => JSON.stringify({apps:window.apps, checked:Date.now()});
        refresh();
    }""")
    assert page.locator("#badge").inner_text() == "2"
    assert "2 updates available" in page.locator("#updates").inner_text()
    assert update_names.all_inner_texts() == ["Drift Player", "WIMPD", manager]
    assert action_colors(page, "#updates button[data-app]") == accents
    assert "8+" not in page.locator("#updates").inner_text()
    page.locator("nav button").first.click()
    assert page.locator("article .meta").all_inner_texts() == ["v2.10 → v2.11", "v1.2.1 → v1.3.0"]
    assert page.evaluate("document.body.scrollWidth <= innerWidth")
    page.locator("nav button").last.click()
    page.evaluate("window.apps.bills = {installed:'1.3.0'}; refresh()")
    assert "1 update available" in page.locator("#updates").inner_text()
    page.evaluate("window.apps.player = {installed:'2.11', issue:'Check failed.'}; refresh()")
    assert "Some apps could not be checked" in page.locator("#updates").inner_text()
    page.evaluate("delete window.apps.player.issue; refresh()")
    assert "No updates found" in page.locator("#updates").inner_text()
    assert page.locator("#badge").is_hidden()
    assert not errors, errors
    print("Layout, browsing, downloads and update controls passed.")
    browser.close()
server.shutdown()
