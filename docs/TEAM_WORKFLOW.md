# Git และการรวมงาน

ฐานปัจจุบันคือ Swing v2 ด่านแรกใน main อย่าเริ่มจาก starter Terminal/API เก่า งานค้างใช้ [CHECKLIST](CHECKLIST.md) ส่วนเหตุผลเปลี่ยนขอบเขตใช้ [PLAN_CHANGES](PLAN_CHANGES.md)

รอบพัฒนานี้ใช้ [PHASE_PLAN](PHASE_PLAN.md) เป็นลำดับหลัก: Antigravity ผ่าน agy.exe CLI เขียนโค้ดทั้งหมด Codex ตรวจ/รัน tests/จัด Git/แพ็ก แล้วผู้ใช้ทดสอบก่อนเปิดเฟสถัดไป ห้ามคุมจอเพื่อใช้งาน Antigravity

## Branch และความรับผิดชอบ

| Branch | ผู้ดูแล | งาน |
|---|---|---|
| main | James ประสานการรวม | รุ่นรวมที่ build/test ผ่าน |
| feat/world-view | James | โลก controller ภาพ/GUI และการเชื่อมระบบ |
| feat/player-combat | Jezz | Player/Enemy/Item กติกาอุปกรณ์ ต่อสู้ EXP/Level |

branch เดิมอาจยังอยู่บนฐาน starter ให้แต่ละคนใช้ clone ของตัวเอง เก็บงานค้างก่อนสลับ branch แล้วรับ main ล่าสุดก่อนเริ่มงานใหม่ ไม่ force push ทับงานทีม

```powershell
git fetch origin
git switch feat/world-view
git merge origin/main
```

Jezz เปลี่ยนเป็น `git switch feat/player-combat` ถ้ามี conflict ให้อ่านการเปลี่ยนทั้งสองฝั่งและคุยกับเจ้าของส่วนที่ชน อย่าเลือกทับทั้งไฟล์โดยไม่ดู

## หนึ่งงานที่ส่งรวม

1. เลือกผลลัพธ์และผู้ดูแลให้ชัด แก้ใน branch ของตน
2. ถ้าเปลี่ยนสูตรหรือ API ให้อัปเดต GAME_DESIGN/PROJECT_PLAN และตรวจส่วนที่อีกคนเรียกใช้
3. รัน Build.ps1 และลองส่วนที่เปลี่ยนด้วยมือ
4. git add เฉพาะ source/resource/test/docs ที่แก้; ไม่เพิ่ม build/release/runtime/JAR/ZIP/log
5. commit/push แล้วส่งรายละเอียดสิ่งที่ผู้เล่นเห็น วิธีลอง และผลตรวจใน PR
6. James รวมหลังตรวจผล แล้วสมาชิกทั้งคู่ fetch/merge main ก่อนทำต่อ

ตัวอย่างไฟล์ของ Jezz ใช้ path ที่มี package แล้ว:

```powershell
git add src/dungeon/Player.java test/RuleVerifier.java docs/GAME_DESIGN.md
git commit -m 'fix: correct player combat rule'
git push -u origin feat/player-combat
```

ใช้เฉพาะไฟล์ที่เปลี่ยนจริง ตัวอย่างไม่ใช่คำสั่งให้ commit ไฟล์เหล่านี้ทุกครั้ง

## Build / ตรวจ / เปิดเล่น

ติดตั้ง JDK 21+ แบบเต็มแล้วรันจาก root repository:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\Build.ps1
.\release\Play.vbs
```

Build ค้นหา JDK หรือรับ `-JdkHome` compile ทุก package พร้อมฟอนต์ สร้าง game.jar และ runtime แล้วรัน RuleVerifier, SwingVerification, MonsterVisualVerifier เส้นทางชนะต้องอยู่ใน test/data/win-route.txt ห้ามข้ามเมื่อ fixture หาย GitHub Actions ตรวจซ้ำบน Windows/JDK 21

คำสั่งเก่า `javac src/*.java` ไม่ครอบคลุมโครงสร้างใหม่ ห้ามใช้แทน build นี้ Portable release ทั้งโฟลเดอร์เปิดได้โดยไม่ต้องติดตั้ง Java บนเครื่องปลายทาง แต่ release ไม่เก็บใน Git

## รวมเฟสที่ผู้ใช้ทดสอบผ่านแล้ว

หลังผู้ใช้แจ้งว่าเฟสที่ทดสอบผ่านแล้ว จึงรวม branch ของเฟสนั้นเข้า integration ตัวอย่างเฟส 0:

```powershell
git fetch origin
git switch codex/roguelike-integration
git merge --no-ff codex/torch-readability
powershell -NoProfile -ExecutionPolicy Bypass -File .\Build.ps1
git push origin codex/roguelike-integration
```

เปลี่ยนชื่อ branch ให้ตรงงานจริง ถ้ารวมแล้วมีข้อผิดพลาดให้แก้และตรวจใหม่ก่อน push อย่า merge branch ที่ยังไม่รับฐาน Swing v2 โดยไม่อ่าน diff

main คงรุ่นเสถียรไว้ ไม่รวมฟีเจอร์ที่ยังรอผู้ใช้ทดสอบ เมื่อเฟส 7 ผ่านและผู้ใช้ยอมรับจึง promote integration เข้า main หรือทำตามคำสั่งเฉพาะของผู้ใช้ branch ที่สร้างรอแต่ยังไม่เริ่มต้องรับฐาน integration ล่าสุดก่อนเขียนโค้ด

## เอกสารที่ต้องอัปเดตตามงาน

| การเปลี่ยน | เอกสาร |
|---|---|
| กติกา/ตำแหน่ง/เงื่อนไขชนะ | GAME_DESIGN |
| คลาส/API/วิธีเชื่อม | PROJECT_PLAN |
| งานเสร็จและงานค้าง | CHECKLIST |
| เปลี่ยน scope/แนวทางหลัก | PLAN_CHANGES และ PROJECT_BRIEF |
| งาน review สมาชิก | A_James / B_Jezz |
| ภาพ/font/UI | ART_GUIDE |
| วิธี build/run | README |

แผนรอบ 1–4 และคำอ้างว่าส่งมอบสองชั้นถูกแทนด้วยสถานะที่ตรวจได้แล้ว ชั้นสองต้องตัดสินใจตาม rubric และพัฒนาแยกก่อนระบุว่าเสร็จ
