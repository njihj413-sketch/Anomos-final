"""Хөтөч дээрх бүрэн туршилт. Ажиллуулах: pip install playwright && playwright install chromium && python tests/e2e_smoke.py
Вэб хавтсыг өөрөө түр серверээр нээж, бүртгэл, даалгавар, барьцаа, нөөцлөлт зэргийг дарж шалгана. Алдаа гарвал 'ERRORS' мөрөнд харагдана."""
import functools, http.server, socketserver, threading, pathlib
W = str(pathlib.Path(__file__).resolve().parent.parent / "web")
class Q(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *a): pass
socketserver.TCPServer.allow_reuse_address = True
srv = socketserver.TCPServer(("127.0.0.1", 8765), functools.partial(Q, directory=W))
threading.Thread(target=srv.serve_forever, daemon=True).start()

from playwright.sync_api import sync_playwright
import json
logs=[]
init="\nwindow.__N=[];\nObject.defineProperty(Notification,'permission',{get:()=>'granted'});\nNotification.requestPermission=async()=>'granted';\nServiceWorkerRegistration.prototype.showNotification=async function(t,o){window.__N=window.__N.filter(n=>n.tag!==o.tag);window.__N.push({tag:o.tag,title:t,close(){window.__N=window.__N.filter(x=>x!==this)}})};\nServiceWorkerRegistration.prototype.getNotifications=async function(f){return window.__N.filter(n=>!f||!f.tag||n.tag===f.tag).map(n=>({tag:n.tag,title:n.title,close(){window.__N=window.__N.filter(x=>x.tag!==n.tag)}}))};\n"
with sync_playwright() as p:
    b=p.chromium.launch();ctx=b.new_context(viewport={'width':390,'height':800},accept_downloads=True);pg=ctx.new_page();pg.add_init_script(init)
    pg.on('pageerror',lambda e:logs.append(('pageerror',str(e)[:300])))
    pg.on('console',lambda m:logs.append(('console',m.text[:200])) if m.type=='error' and 'Failed to load' not in m.text else None)
    pg.on('dialog',lambda d:d.accept())
    pg.route('**/fonts.g*/**',lambda r:r.abort())
    pg.goto('http://127.0.0.1:8765/index.html');pg.wait_for_timeout(800)
    pg.click('button:has-text("Бүртгүүлэх")');pg.wait_for_timeout(200)
    pg.fill('#an','Бат');pg.fill('#au','bat_1');pg.fill('#ap','secret12');pg.fill('#ap2','secret12')
    pg.locator('button.wide:has-text("Бүртгүүлэх")').click();pg.wait_for_timeout(1500)
    print('after register quiz',pg.locator('text=Тавтай морил').count())
    pg.click('text=Эхлэх')
    for i in range(13):
        pg.locator('.scale label').nth(2+(i%3)).click();pg.wait_for_timeout(300)
    pg.wait_for_timeout(300);pg.click('text=Даалгавраа гаргах');pg.wait_for_timeout(800)
    pg.evaluate("U().settings.preview=true;save();render()");pg.wait_for_timeout(300)
    d=pg.locator('details').first;d.locator('summary').click()
    d.locator('input[type=number]').fill('10');d.locator('input[type=checkbox]').first.check();pg.wait_for_timeout(200)
    print('contract visible',d.locator('text=Зээлийн гэрээ').first.is_visible())
    d.locator('input[type=checkbox]').nth(1).check();d.locator('button:has-text("Барьцаа тавих")').click();pg.wait_for_timeout(500)
    print('debts',pg.evaluate("U().debts.length"),'stake',pg.evaluate("ensureDay(U()).some(t=>t.stake==10)"))
    pg.locator('button:has-text("Хийж дууслаа")').first.click();pg.wait_for_timeout(500)
    c1=pg.evaluate("U().coins");print('coins after',c1,'undo btn',pg.locator('#toast button:has-text("Буцаах")').count())
    pg.locator('#toast button:has-text("Буцаах")').click();pg.wait_for_timeout(400)
    print('coins after undo',pg.evaluate("U().coins"))
    pg.locator('button:has-text("Хийж дууслаа")').first.click();pg.wait_for_timeout(500)
    pg.click('text=Биелсэн даалгаврыг харах');pg.wait_for_timeout(300)
    print('auto-queued',pg.evaluate("U().retry.length"));pg.click('button:has-text("Маргааш гарна")');pg.wait_for_timeout(300);print('toggled off',pg.evaluate("U().retry.length"))
    for tname in ['Түүх','Хэтэвч','Чадвар','Найз','Шийтгэл']:
        pg.click(f'nav button:has-text("{tname}")');pg.wait_for_timeout(250)
    pg.click('nav button:has-text("Түүх")');pg.click('button:has-text("Биелсэн")');pg.wait_for_timeout(200)
    pg.click('nav button:has-text("Хэтэвч")');pg.locator('button:has-text("Төлөх")').first.click();pg.wait_for_timeout(300)
    print('debts paid',pg.evaluate("U().debts.every(g=>g.paid)"),pg.evaluate("U().coins"))
    pg.locator('.top button').click();pg.wait_for_timeout(300)
    pg.fill('#sn','Бат2');pg.locator('button:has-text("Хадгалах")').first.click();pg.wait_for_timeout(300)
    with pg.expect_download() as dl:
        pg.click('button:has-text("Өгөгдөл татах")')
    path=dl.value.path();print('export ok',json.load(open(path))['app'])
    pg.set_input_files('input[accept*="json"]',path);pg.wait_for_timeout(2500)
    print('after import name',pg.evaluate("U()&&U().name"))
    pg.locator('.top button').click();pg.wait_for_timeout(300)
    pg.fill('#po','secret12');pg.fill('#pn','newpass99');pg.click('button:has-text("Нууц үг солих")');pg.wait_for_timeout(500)
    pg.locator('button:has-text("Гарах")').first.click();pg.wait_for_timeout(1500)
    pg.fill('#au','bat_1');pg.fill('#ap','newpass99');pg.locator('button.wide:has-text("Нэвтрэх")').click();pg.wait_for_timeout(1800)
    print('relogin ok',pg.evaluate("!!U()"),pg.evaluate("U().name"))
    pg.locator('.top button').click();pg.wait_for_timeout(300)
    print('diag card',pg.locator('text=Оношилгоо').count(),pg.locator('pre').inner_text()[:60].replace('\\n',' | '))
    pg.evaluate("setTimeout(()=>{throw new Error('тест алдаа')},0)");pg.wait_for_timeout(300);pg.evaluate('render()')
    print('error captured','тест алдаа' in pg.locator('pre').inner_text())
    print('ERRORS',logs)
    b.close()
