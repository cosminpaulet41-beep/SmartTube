#!/usr/bin/env python3
# SmartTube Hunys Mobile — probă automată pe emulator (capturi de ecran + jurnal)
# Automatic smoke test on an emulator (screenshots + log). Hunys with Claude AI (MIT).
import os
import re
import subprocess
import sys
import time

PKG = "org.smarttube.mobile.hunys"
OUT = sys.argv[2] if len(sys.argv) > 2 else "smoke"
APK = sys.argv[1]
os.makedirs(OUT, exist_ok=True)
step = [0]


def adb(*args, check=False, capture=False):
    cmd = ["adb"] + list(args)
    print("$", " ".join(cmd), flush=True)
    if capture:
        return subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=120).stdout
    subprocess.run(cmd, check=check, timeout=180)


def shot(name):
    step[0] += 1
    path = os.path.join(OUT, "%02d-%s.png" % (step[0], name))
    data = adb("exec-out", "screencap", "-p", capture=True)
    with open(path, "wb") as f:
        f.write(data)
    print("screenshot", path, len(data), flush=True)


def ui_dump():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("exec-out", "cat", "/sdcard/ui.xml", capture=True).decode("utf-8", "ignore")
    return xml


def find_bounds(xml, rid=None, text=None):
    for node in re.findall(r"<node [^>]*>", xml):
        if rid and ('resource-id="%s:id/%s"' % (PKG, rid)) not in node:
            continue
        if text and ('text="%s"' % text) not in node:
            continue
        m = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
        if m:
            return [int(v) for v in m.groups()]
    return None


def find_contains(xml, part):
    for node in re.findall(r"<node [^>]*>", xml):
        m = re.search(r'text="([^"]*)"', node)
        if m and part in m.group(1):
            b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
            if b:
                return [int(v) for v in b.groups()]
    return None


def tap_tab(xml, index):
    nav = find_bounds(xml, rid="hm_bottom_nav")
    if not nav:
        return False
    width = nav[2] - nav[0]
    x = nav[0] + width * (2 * index + 1) // 8
    y = nav[1] + 70
    adb("shell", "input", "tap", str(x), str(y))
    return True


def tap_center(b):
    adb("shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))


def wait(sec):
    time.sleep(sec)


adb("logcat", "-c")
adb("install", "-r", "-g", APK)
adb("shell", "am", "start", "-n", PKG + "/com.liskovsoft.smartyoutubetv2.mobile.ui.SplashActivity")
wait(35)
shot("home")
xml = ui_dump()
open(os.path.join(OUT, "home.xml"), "w").write(xml)

card = find_bounds(xml, rid="hm_thumb")
if card:
    tap_center(card)
else:
    # Rezervă: un clip prin link / fallback: a video through a link
    adb("shell", "am", "start", "-a", "android.intent.action.VIEW", "-d", "https://www.youtube.com/watch?v=jNQXAC9IVRw", PKG)
wait(30)
shot("player")
xml = ui_dump()
open(os.path.join(OUT, "player.xml"), "w").write(xml)

video = find_bounds(xml, rid="hm_touch")
if video:
    tap_center(video)
    wait(1.5)
    shot("controls")
    # dublă atingere în dreapta / double tap on the right
    x = video[0] + (video[2] - video[0]) * 3 // 4
    y = (video[1] + video[3]) // 2
    adb("shell", "input tap %d %d & sleep 0.12; input tap %d %d" % (x, y, x, y))
    wait(0.3)
    shot("double-tap")
    wait(4)
    # glisare în sus pe clip: tot ecranul / swipe up on the video: full screen
    cx = (video[0] + video[2]) // 2
    cy = (video[1] + video[3]) // 2
    adb("shell", "input", "swipe", str(cx), str(cy + 60), str(cx), str(cy - 200), "150")
    wait(4)
    shot("fullscreen")
    # glisare în jos: înapoi / swipe down: back
    adb("shell", "input", "swipe", "1170", "300", "1170", "800", "150")
    wait(4)
    shot("after-swipe-down")
    # glisare în jos pe playerul de sus: mini-player peste Acasă / swipe down on the top player: mini player over Home
    xml = ui_dump()
    video = find_bounds(xml, rid="hm_touch") or video
    cx = (video[0] + video[2]) // 2
    cy = (video[1] + video[3]) // 2
    adb("shell", "input", "swipe", str(cx), str(cy - 60), str(cx), str(cy + 260), "150")
    wait(5)
    shot("mini-player")
    xml = ui_dump()
    open(os.path.join(OUT, "mini.xml"), "w").write(xml)
    mini = find_bounds(xml, rid="hm_mini_bar")
    if mini:
        adb("shell", "input", "tap", str(mini[0] + 300), str((mini[1] + mini[3]) // 2))
        wait(5)
        shot("restored-player")

# derulăm informațiile / scroll the info list
adb("shell", "input", "swipe", "540", "1900", "540", "1000", "300")
wait(3)
shot("player-scrolled")

xml = ui_dump()
comments = find_bounds(xml, rid="hm_comments_box")
pills = find_bounds(xml, rid="hm_actions")
adb("shell", "input", "keyevent", "4")
wait(4)
shot("home-again")

xml = ui_dump()
search = find_bounds(xml, rid="hm_search")
if search:
    tap_center(search)
    wait(4)
    adb("shell", "input", "text", "lofi")
    wait(3)
    shot("search-typing")
    adb("shell", "input", "keyevent", "66")
    wait(15)
    shot("search-results")
    adb("shell", "input", "keyevent", "4")
    wait(3)

xml = ui_dump()
if tap_tab(xml, 3):
    wait(12)
    shot("tab-you")

xml = ui_dump()
open(os.path.join(OUT, "you.xml"), "w").write(xml)
for label in ("Settings", "Setări"):
    chip = find_bounds(xml, text=label)
    if chip:
        tap_center(chip)
        wait(6)
        shot("settings")
        xml2 = ui_dump()
        open(os.path.join(OUT, "settings.xml"), "w").write(xml2)
        hunys = find_bounds(xml2, text="Hunys settings") or find_bounds(xml2, text="Setări Hunys")
        if hunys:
            tap_center(hunys)
            wait(4)
            shot("hunys-settings")
            adb("shell", "input", "swipe", "540", "1800", "540", "700", "300")
            wait(2)
            shot("hunys-settings-scrolled")
            adb("shell", "input", "keyevent", "4")
            wait(3)
        first = find_bounds(ui_dump(), rid="hm_icon")
        if first:
            tap_center(first)
            wait(4)
            shot("settings-dialog")
            adb("shell", "input", "keyevent", "4")
            wait(2)
        break

xml = ui_dump()
if tap_tab(xml, 1):
    # Fila Shorts deschide Shorts pe tot ecranul / the Shorts tab opens full-screen Shorts
    wait(15)
    shot("tab-shorts")
    xml = ui_dump()
    open(os.path.join(OUT, "shorts.xml"), "w").write(xml)
    if find_bounds(xml, rid="hm_shorts_pager"):
        adb("shell", "input", "swipe", "540", "1700", "540", "500", "200")
        wait(6)
        shot("shorts-next")
        open(os.path.join(OUT, "shorts-next.xml"), "w").write(ui_dump())
        more = find_bounds(ui_dump(), rid="hm_short_more")
        if more:
            tap_center(more)
            wait(3)
            shot("shorts-menu")
            adb("shell", "input", "keyevent", "4")
            wait(2)
        adb("shell", "input", "keyevent", "4")
        wait(5)
        shot("after-shorts")

xml = ui_dump()
if tap_tab(xml, 2):
    wait(8)
    shot("tab-subscriptions")

xml = ui_dump()
if tap_tab(xml, 0):
    wait(8)

xml = ui_dump()
account = find_bounds(xml, rid="hm_account")
if account:
    tap_center(account)
    wait(5)
    shot("account-menu")
    xml2 = ui_dump()
    sign = find_bounds(xml2, text="Sign in")
    if sign:
        tap_center(sign)
        wait(10)
        shot("sign-in")
        adb("shell", "input", "keyevent", "4")
        wait(3)
    else:
        adb("shell", "input", "keyevent", "4")
        wait(2)

xml = ui_dump()
moon = find_bounds(xml, rid="hm_moon")
if moon:
    tap_center(moon)
    wait(3)
    shot("moon")
    adb("shell", "input", "keyevent", "4")
    wait(2)

# rotire: tableta / ecran lat / rotation: wide screen
adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
adb("shell", "settings", "put", "system", "user_rotation", "1")
wait(5)
shot("landscape-home")
adb("shell", "settings", "put", "system", "user_rotation", "0")
wait(3)

log = adb("logcat", "-d", "-v", "time", capture=True).decode("utf-8", "ignore")
open(os.path.join(OUT, "logcat.txt"), "w").write(log)
crashes = [l for l in log.splitlines() if "FATAL EXCEPTION" in l or "AndroidRuntime" in l]
open(os.path.join(OUT, "crashes.txt"), "w").write("\n".join(crashes) if crashes else "no crashes")
print("crash lines:", len(crashes))
