# OOP_Game — The Sunken Ward

เกม Java OOP สำรวจดันเจี้ยนแบบ First Person ASCII รุ่นหลักปัจจุบันคือ **Swing v2 / ด่านแรก** เปิดเป็นหน้าต่างเกม กดเดินและหันได้ทันทีโดยไม่ต้อง Enter ข้อความในเกมเป็นภาษาอังกฤษ

![หน้าจอ Swing v2](docs/images/gameplay.png)

ภาพจากตัววาดเกมจริง ใช้สถานะทดสอบที่สวมดาบและเกราะ

## Build และเปิดเล่นบน Windows

ต้องมี **JDK 21 ขึ้นไปแบบเต็ม** ซึ่งมี `javac`, `jar` และ `jlink` สคริปต์หา JDK จาก `JAVA_HOME`, PATH หรือโฟลเดอร์ติดตั้ง Java ได้

```powershell
git clone https://github.com/Rrom4ll/OOP_Game.git
cd OOP_Game
powershell -NoProfile -ExecutionPolicy Bypass -File .\Build.ps1
.\release\Play.vbs
```

Build จะ compile โค้ด ทดสอบกติกา/GUI/ขนาดมอน และสร้าง `release/` พร้อม Java Runtime สำหรับ Windows หลัง build แล้วคัดลอกทั้ง `release/` ไปเปิดด้วย `Play.vbs` ได้โดยไม่ต้องติดตั้ง Java บนเครื่องปลายทาง หรือใช้ `Play.cmd` ในโฟลเดอร์เดียวกัน

หากหา JDK ไม่พบ ระบุโฟลเดอร์ JDK ที่ติดตั้งจริง:

```powershell
.\Build.ps1 -JdkHome 'C:\path\to\jdk-21'
```

ถ้ามี Java 21+ อยู่แล้ว เปิด JAR ได้ด้วย `java -jar game.jar` ส่วน `src/Main.java` เป็นทางเข้าเดียวกันสำหรับ IDE ต้อง compile โค้ดทุก package และใส่ `resources/` ใน classpath ด้วย

## ปุ่มเล่น

| ปุ่ม | การทำงาน |
|---|---|
| W | เดิน / ตีมอนติดกันตรงหน้า / เปิดประตู |
| A / D | หันซ้าย / ขวา 90 องศา |
| E | หน้า Skill เลือกดูรายละเอียด เรียนด้วย WP และกด Use เพื่อเตรียมสกิล |
| I | กระเป๋า ใช้เลข 1–9 หรือเลือกของแล้ว Equip/Unequip/Use |
| M | แผนที่ส่วนที่สำรวจแล้ว กด M หรือ Esc เพื่อปิด |
| F3 | เปิด–ปิด Log |
| Esc | ปิดหน้าต่างย่อย / เมนูพักเกม |
| R | เริ่มใหม่หลังชนะหรือแพ้; ระหว่างเล่นใช้ Pause → Restart |
| Q | ออกจากเกม |

เริ่มมือเปล่า เก็บของแล้วต้องสวมเอง หา Copper → Silver → Iron Key เปิดประตู แล้วไปบันได `(28,3)` เพื่อจบด่านแรก **ยังไม่มีชั้นสองให้เล่น**

เริ่ม Mana 10/10 โจมตีปกติที่โดนมอนฟื้น Mana 2; Level up เพิ่ม Max Mana 2 ฟื้น Mana 5 และให้ WP 1 มอนแต่ละตัวให้ WP 1 เมื่อกำจัด เปิด E เพื่อเรียน **Surge** ที่ Level 2 ด้วย 3 WP แล้วใช้ 5 Mana เพื่อเพิ่ม ATK +5 สำหรับการโจมตีจริงครั้งถัดไป แสดงเป็น `ATK 8 (+5)` สกิลที่ Level ยังไม่ถึงจะไม่ปรากฏ และ `[NEW]` จะหายเมื่อเลือกดู Detail เท่านั้น

## โครงโปรเจกต์

- `src/dungeon/`: กติกา ผู้เล่น มอน ไอเทม ประตู และแผนที่
- `src/dungeon/swing/`: หน้าต่าง ปุ่ม ภาพ ASCII HUD และแอนิเมชัน
- `resources/fonts/`: Pixelify Sans และใบอนุญาต; ตัวเลขใช้ฟอนต์ที่อ่านชัดแยกจากตัวหนังสือ
- `test/`: ทดสอบกติกา GUI และมอนที่ต้องโตต่อเนื่องเมื่อเดินเข้าใกล้
- `test/data/win-route.txt`: เส้นทางทดสอบจบด่านด้วยคำสั่งเล่นปกติ
- `launcher/`: ต้นฉบับตัวเปิดเกมที่ build คัดลอกไป `release/`
- `docs/`: แผนงาน กติกา เช็กลิสต์ และหน้าที่ทีมที่อัปเดตแล้ว

Git เก็บ source, ทรัพยากร, tests และเอกสาร ส่วน `build/`, `release/`, JAR และ Runtime สร้างใหม่ด้วย Build.ps1 และไม่เก็บใน Git

## เอกสารทีม

| เอกสาร | ใช้อ่านเรื่อง |
|---|---|
| [Checklist](docs/CHECKLIST.md) | ทำเสร็จแล้ว / ยังต้องทำ |
| [แผนเฟสและ branch](docs/PHASE_PLAN.md) | ลำดับเฟส 0–7, Antigravity CLI เขียนโค้ด และจุดรอผู้ใช้ทดสอบ |
| [คู่มือทดสอบแต่ละเฟส](docs/PLAYTEST_GUIDE.md) | เปิดชุดเล่นแยกและตรวจผลก่อนเริ่มเฟสถัดไป |
| [การเปลี่ยนแผน](docs/PLAN_CHANGES.md) | Terminal → Swing และสิ่งที่เลื่อนหรือตัดออก |
| [กติกา](docs/GAME_DESIGN.md) | พฤติกรรมและค่าที่ใช้จริง |
| [โครงสร้างและ API](docs/PROJECT_PLAN.md) | คลาส เมธอด และจุดเชื่อมปัจจุบัน |
| [ภาพรวม](docs/PROJECT_BRIEF.md) | ขอบเขตของตัวเล่นรุ่นนี้ |
| [James](docs/A_James.md) / [Jezz](docs/B_Jezz.md) | ส่วนที่ดูแลและงานตรวจต่อ |
| [อาร์ต/UI](docs/ART_GUIDE.md) | ภาพ ASCII ฟอนต์ สี และข้อกำหนดหน้าจอ |
| [วิชา OOP](docs/COURSE_SCOPE.md) | แนวคิดที่ใช้จริงและสิ่งที่ต้องอธิบาย |
| [Git workflow](docs/TEAM_WORKFLOW.md) | ส่งงาน รวมงาน และทดสอบ |

Terminal frontend เดิมยังรันร่วมกับ core ได้ด้วย `java -cp game.jar dungeon.Main --plain --size 120x40` แต่ไม่ใช่ UI หลักของ v2; การรับปุ่มแบบทันทีและแอนิเมชันอยู่ใน Swing
