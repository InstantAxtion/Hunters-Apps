"""Export the catalog's H to Android adaptive and themed icon layers."""
from pathlib import Path
from playwright.sync_api import sync_playwright

root = Path(__file__).resolve().parents[1]
out = root / "app/res/drawable-xxxhdpi"
out.mkdir(exist_ok=True)

with sync_playwright() as playwright:
    browser = playwright.chromium.launch(executable_path="/usr/bin/chromium")
    # At xxxhdpi each 108 dp adaptive layer is 432 pixels. Leave 18 dp on
    # each edge for launcher motion and keep the H inside the 66 dp safe zone.
    page = browser.new_page(viewport={"width": 432, "height": 432})
    page.set_content('<body style="margin:0">')
    page.add_script_tag(path=root / "app/assets/icons.js")
    for layer in ("sky", "symbol", "mono"):
        page.evaluate("""layer => {
            document.body.innerHTML = artwork('hunters');
            const icon = document.querySelector('svg');
            icon.setAttribute('viewBox', '-25 -25 150 150');
            icon.querySelector('[clip-path]').removeAttribute('clip-path');
            icon.querySelector('.rim').remove();
            icon.querySelector(layer === 'sky' ? '.symbol' : '.sky').remove();
            if (layer === 'mono') {
                icon.querySelector('.symbol').removeAttribute('style');
                for (const path of icon.querySelectorAll('.symbol path')) path.setAttribute('fill','white');
            }
        }""", layer)
        page.screenshot(path=out / f"launcher_{layer}.png", omit_background=True)
    browser.close()
