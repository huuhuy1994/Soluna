from drv import *
PKG="com.soluna.weather.thu"
try:
    quiet()
    say(adb("install","-r","-g","/tmp/out/app.apk",timeout=300))
    for p in "ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_CALENDAR WRITE_CALENDAR POST_NOTIFICATIONS".split(): sh(f"pm grant {PKG} android.permission.{p}")
    adb("emu","geo","fix","105.75","20.97")
    sh("logcat -b crash -c"); sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(14)
    shot("0_hoi"); tap("Huỷ",need=False); tap("Để sau",need=False); tap("Hủy",need=False); crash("mở"); shot("1_thoitiet"); scroll(900); shot("2_cuon",.4)
    L=["Thời tiết","Lịch","Widget","Cài đặt"]
    tap("Lịch",True,wait=2.5); shot("3_lich"); crash("lịch")
    tap("Widget",True,wait=2.5); shot("4_widget"); scroll(1000); shot("5_widget2"); crash("widget")
    tap("Cài đặt",True,wait=2.5); shot("6_caidat"); scroll(900); shot("7_caidat2"); scroll(-1200)
    for k,t in enumerate(["Tự cập nhật","Nhắc nhở","Lịch trình trong ngày","Hiển thị"]):
        tap(t,wait=1.5); shot(f"8_o{k}"); tap(t,wait=1.2)
    crash("cài đặt")
    tap("Thời tiết",True,wait=2); dock_demo(L,"dock")
    n=[x for x in nodes() if x.get("checkable")=="true"]
    if n:
        say("switch", len(n)); x,y=center(n[0]); sh(f"input tap {x} {y}"); shot("9_congtac_dang",0.05); shot("9_congtac_sau",.8)
    sh("am force-stop "+PKG); sh("settings put system font_scale 1.3"); sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(8); shot("a_chu_lon"); crash("chữ lớn")
except Exception: bad(traceback.format_exc())
finish()
