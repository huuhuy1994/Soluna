from drv import *
PKG="com.soluna.weather.thu"
def ensure():
    if PKG not in sh("dumpsys activity activities | grep -m1 topResumed"): say("mở lại"); sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(6)
def dong():
    if not tap("Đóng",True,need=False,wait=2): sh("input keyevent 4"); time.sleep(2)
    ensure()
try:
    quiet()
    say(adb("install","-r","-g","/tmp/out/app.apk",timeout=300))
    for p in "ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_CALENDAR WRITE_CALENDAR POST_NOTIFICATIONS".split(): sh(f"pm grant {PKG} android.permission.{p}")
    adb("emu","geo","fix","105.75","20.97")
    sh("logcat -b crash -c"); sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(16)
    shot("0_hoi"); dong(); crash("mở"); time.sleep(2); idle_frames(PKG,"thời tiết"); shot("1_thoitiet"); scroll(900); shot("2_cuon",1.5); scroll(900); shot("2b_cuon",1.5)
    tap("Giờ ra đường",wait=1.5,need=False); shot("2c_mo"); scroll(-3000); scroll(-3000); time.sleep(1)
    tap("Radar mưa",True,wait=6); shot("3_radar"); crash("radar"); dong()
    tap("Đổi địa điểm",True,need=False,wait=2) or tap("Hà Nội",wait=2,need=False); shot("4_diadiem"); crash("địa điểm"); dong()
    L=["Thời tiết","Lịch","Widget","Cài đặt"]
    tap("Lịch",True,wait=2.5); shot("5_lich"); crash("lịch"); tap("Giờ Hoàng đạo",wait=1.5); shot("5b_gio"); tap("Giờ Hoàng đạo",wait=1)
    tap("Đổi ngày Dương và Âm",True,wait=2); shot("5c_doi"); crash("đổi ngày"); dong()
    w=[int(x) for x in re.findall(r"\d+",sh("wm size"))[-2:]]
    # thanh chọn nằm ngay dưới tiêu đề
    def chon(k): 
        sh(f"input tap {int(w[0]*(k+.5)/3)} {int(w[1]*.153)}"); time.sleep(1.8)
    chon(1); shot("6_thang"); crash("tháng"); scroll(700); shot("6b_thang"); scroll(-2000)
    chon(2); shot("7_sukien"); crash("sự kiện"); scroll(900); shot("7b_sukien"); scroll(-2000)
    tap("Thêm sự kiện",True,wait=2.5); shot("8_them"); crash("thêm")
    tap("Tên, ví dụ: Sinh nhật mẹ",True,need=False,wait=1.5); sh("input text SinhNhatMe"); time.sleep(1); shot("8b_go"); sh("input keyevent 4"); time.sleep(1); tap("Lưu sự kiện",wait=2,need=False); shot("8c_luu"); crash("lưu")
    tap("Widget",True,wait=2.5); shot("9_widget"); scroll(1000); shot("9b_widget"); crash("widget")
    tap("Cài đặt",True,wait=2.5); shot("a_caidat"); scroll(900); shot("a2_caidat"); scroll(-1200)
    for k,t in enumerate(["Tự cập nhật","Nhắc nhở","Hiển thị"]):
        tap(t,wait=1.5); shot(f"b_o{k}"); tap(t,wait=1.2)
    crash("cài đặt")
    tap("Nhắc nhở",wait=1.5); tap("Giờ nhắc",wait=2,need=False); shot("c_chongio"); crash("chọn giờ"); dong()
    tap("Thời tiết",True,wait=2); dock_demo(L,"dock")
    sh("am force-stop "+PKG); sh("settings put system font_scale 1.3"); sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(8); shot("z_chu_lon"); crash("chữ lớn")
except Exception: bad(traceback.format_exc())
finish()
