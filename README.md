# OOP_Game — Floor 1: The Sunken Ward

เกม Java OOP แนว Roguelike First-Person ASCII Dungeon Crawler รุ่นหลักคือ **Swing v2 — Floor 1: The Sunken Ward** (ครบ Phases 0–7) เปิดเป็นหน้าต่างเกม กดเดินและหันได้ทันทีโดยไม่ต้อง Enter ข้อความในเกมเป็นภาษาอังกฤษ

![หน้าจอ Swing v2](docs/images/gameplay.png)

## ฟีเจอร์หลักที่พัฒนาเสร็จแล้ว (Floor 1)

- **แผนที่สุ่มทั้งผังและขนาดตาม Seed:** สุ่มขนาด `Small (25×19)`, `Medium (35×25)`, `Large (45×31)` พร้อมตรวจสอบเส้นทางหลัก `Copper → Silver → Iron → Stairs` ด้วย `DungeonValidator` (ไม่มี bypass/softlock และจุดเกิดปลอดภัย)
- **การ์ดรางวัลเลเวลอัป (Phase 1):** ลดโบนัสอัตโนมัติ (`+1 Max HP`, `+1 Max Mana`, `+1 WP`, `+0 ATK`) แล้วสุ่มการ์ดสถานะ 3 ใบต่อเลเวล ซ่อน rarity ด้านหลังการ์ด เปิดทีละใบ (Normal ขาว / Rare ฟ้า / Epic ม่วง / Legendary แดง + burst หลังเปิด) เลือก 1 ใบ ยืนยันชัดเจน และรองรับคิวหลายเลเวล
- **หีบ 3 ประเภทบนโลก (Phases 2–3):** หีบปิดหน้าตาเหมือนกันทุกประเภท (ไม่สปอยล์) เปิดได้ครั้งเดียว เผยประเภทด้วยเอฟเฟกต์สีแยกจากขอบ rarity: **แดง** = Equipment (`Iron Sword` / `Leather Armor`, เข้ากระเป๋าไม่ auto-equip), **เขียว** = Status, **ฟ้า** = Skill (สุ่มทุกสกิลในคลัง เรียนทันทีไม่เสีย WP และสกิลซ้ำอัปพลัง `+50%` ของ Base ใบที่รับแบบไม่ทบต้น เก็บเศษครึ่งหน่วย)
- **ระบบ Mana, WP และสกิลสองสาย:** โจมตีปกติฟื้น Mana 2; สกิลสายเลเวลสุ่มเข้ารายการเสนอแล้วจ่าย WP เรียน (คลังปัจจุบันมีเฉพาะ `Surge` และ pool เฉพาะหีบเว้นว่างไว้ให้ขยายได้โดยไม่แต่งเนื้อหาเพิ่ม)
- **เทิร์นโลกเดียวและ AI ศัตรู (Phase 4):** `W`/`A`/`D`, ตี, ไขประตู, Equip/ดื่มยา, ใช้สกิล และเปิดหีบกิน 1 `worldTurn` (ไม่มีปุ่ม `S` ถอยหลัง); มอน Pursuer ตรวจจับ 4 ช่อง เดิน 1 ช่องต่อ 2 เทิร์น ง้างเตือน `! WINDING UP` อย่างน้อย 1 เทิร์นก่อนตี และหยุดตรงจุดเดิมเมื่อหลุด leash 6; ยามหน้าประตู Silver/Iron (`GuardBehavior`) ไม่เคลื่อนที่จากตำแหน่ง
- **ทางเลือกเสี่ยงแลกรางวัล (Phase 6):** **หีบต้องสาป (`Cursed Chest`)** แสดงหน้าต่างยืนยันค่าใช้จ่าย (`-4 HP` แบบไม่ถึงตาย หรือ `-4 Mana`) และคำรับรองรางวัลระดับ `IMPROVED` (อย่างน้อย 1 ใบ `Rare+`) ก่อนจ่าย (กด Leave เสีย 0 เทิร์น 0 ทรัพยากร ไม่ reroll) และ **Elite Goblin** ในห้องทางเลือกที่สงบนิ่งจนกว่าผู้เล่นจะโจมตีเอง (`Attack to engage`) เพื่อปลดผนึก `Elite Chest` — Relic พักไว้ (deferred)
- **ฉากและฟอนต์:** คบเพลิง 4 เฟรมติดผนัง, มอนขยายต่อเนื่องตามระยะ, ตัวอักษร Pixelify Sans + ตัวเลข monospace หนาอ่านชัด, Minimal Map ปรับสเกลอัตโนมัติตามขนาดแผนที่ และแสดง `Seed` ใน Log (`F3`) กับหน้าสรุปจบเกมโดยไม่เพิ่ม HUD รกจอ

> **ขอบเขตที่ยังไม่ได้ทำ / เลื่อนไว้:** ชั้นสองที่เล่นได้, Relic/ช่อง Relic, ระบบเซฟ, ร้านค้า/เงิน และ Multiplayer ยังไม่มีในรุ่นนี้

## Build, Verify All และเปิดเล่นบน Windows

ต้องมี **JDK 21 ขึ้นไปแบบเต็ม** (`javac`, `jar`, `jlink`) สคริปต์ค้นหา JDK อัตโนมัติจาก `JAVA_HOME`, `PATH` หรือ `Program Files`

```powershell
git clone https://github.com/Rrom4ll/OOP_Game.git
cd OOP_Game
powershell -NoProfile -ExecutionPolicy Bypass -File .\Build.ps1 -VerifyAll
.\release\Play.vbs
```

`Build.ps1` (และ `-VerifyAll`) จะ compile `--release 21`, รวมฟอนต์ ใบอนุญาต และเสียง WAV เข้า `game.jar`, สร้าง portable Windows `runtime/` (Java `java.desktop`), คัดลอกตัวเปิดทั้งหมดเข้า `release/` และรันชุดตรวจอัตโนมัติครบ **11 suites แบบ fail-fast** (โหลด `game.jar` ก่อนและไม่ข้ามหาก fixture/verifier หาย)

หลัง build แล้วสามารถย้ายทั้งโฟลเดอร์ `release/` ไปเปิดบนเครื่อง Windows อื่นได้โดยไม่ต้องติดตั้ง Java:
- **`release\Play.vbs`** (แนะนำ) / **`release\Play.cmd`**: เปิดเกมรอบสุ่มปกติ (ไม่มีปุ่ม debug ใน HUD)
- **`release\ReviewScenarios.vbs`** / **`release\ReviewScenarios.cmd`**: ตัวเปิด **แยกต่างหาก** สำหรับเล่นฉากทดสอบที่กำหนดผลได้ (Card Rarities & Level Queue, หีบ 3 ประเภท, Duplicate Surge, Pursuit + Guard, Optional Risk Rooms และแมพ Small/Medium/Large ตาม seed) โดยใช้เอนจินและกติกาเกมจริงทุกประการ

ตัวอย่างคำสั่ง CLI/Launcher สำหรับทำซ้ำ Seed หรือฉากทดสอบ:

```powershell
.\release\Play.cmd --seed 2002 --map-size medium
.\release\ReviewScenarios.cmd --list-scenarios
.\release\ReviewScenarios.cmd --scenario optional-risk-rooms
.\release\Play.cmd --fixed-map
```

หากหา JDK ไม่พบ ระบุโฟลเดอร์ JDK ที่ติดตั้งจริง:

```powershell
.\Build.ps1 -JdkHome 'C:\path\to\jdk-21' -VerifyAll
```

## ปุ่มเล่น (Swing — ไม่ต้อง Enter)

| ปุ่ม | การทำงาน |
|---|---|
| `W` | เดินไปข้างหน้า / ตีมอนติดกัน (หรือโจมตี Elite ที่สงบอยู่) / ไขประตู / เปิดหีบ |
| `A` / `D` | หันซ้าย / ขวา 90 องศา (กิน 1 เทิร์นโลก; ไม่มีปุ่ม `S`) |
| `E` | หน้า Skill ดูรายละเอียด, เรียนด้วย WP (ปิดชั่วคราวขณะโดนไล่/ประชิด) และกด Use |
| `I` | กระเป๋า เลือกรายการด้วยลูกศร กด `1–9` หรือ `Enter` เพื่อ Equip/Unequip/ดื่มยา |
| `M` | แผนที่ส่วนที่สำรวจแล้ว (`M` / `Esc` เพื่อปิด) |
| `F3` | เปิด–ปิด Log (แสดง Seed และขนาดแผนที่ด้านบนเสมอ) |
| `1` / `2` / `3`, `Left`/`Right`, `Enter` | เปิดการ์ดรางวัลทีละใบ เลือก 1 ใบ และยืนยันรับรางวัล |
| `Enter` / `Y` หรือ `Esc` / `N` | ยืนยันจ่ายหรือปฏิเสธในหน้าต่าง `Cursed Chest` |
| `Esc` | ปิดหน้าต่างย่อย หรือเปิดเมนู Pause (Resume / Restart / Quit); ไม่สามารถข้ามหน้ารับรางวัลบังคับ |
| `M` / `Left` / `Right` ใน Pause | ปิดหรือเปิดเสียง และลดหรือเพิ่มระดับเสียง |
| `R` | เริ่มรอบใหม่หลังชนะ/แพ้ (ระหว่างเล่นใช้ Pause → Restart) |
| `Q` | ออกจากเกมอย่างสะอาด |

## โครงโปรเจกต์

- `src/Main.java`: ทางเข้าเกมสำหรับ IDE ส่งต่อไป `dungeon.swing.SwingMain`
- `src/dungeon/`: Core กติกาเกม, Reward/Chest/Skill catalogs & configs, AI (`EnemyBehavior`), Procedural generator & validator, `ReviewScenarios`, และ Terminal frontend รอง
- `src/dungeon/swing/`: Swing UI, ฉาก First Person, คบเพลิง/มอน/หีบ, แอนิเมชัน, Overlay ต่าง ๆ และ `ReviewScenarioLauncherMain`
- `resources/fonts/`: Pixelify Sans และใบอนุญาต SIL OFL
- `resources/audio/`: เสียงบรรยากาศ เอฟเฟกต์ และเสียงปุ่ม ไฟล์ `door.wav` ใช้กับการเปิดหีบจนกว่าจะมี `chest-open.wav` [รายการไฟล์เสียง](resources/audio/README.md)
- `test/`: ชุดตรวจอัตโนมัติทั้ง 11 suites + `test/data/win-route.txt` (ผังอ้างอิง `--fixed-map` สำหรับ regression)
- `launcher/`: ต้นฉบับ `Play.vbs`, `Play.cmd`, `ReviewScenarios.vbs`, `ReviewScenarios.cmd`, `Launch.ps1`, `README.txt`
- `docs/`: เอกสารกติกา, โครงสร้าง/Mermaid, คู่มือเพิ่มเนื้อหา และเช็กลิสต์

> Git เก็บเฉพาะ source, resources, tests, launcher และ docs ส่วน `build/`, `release/`, `game.jar`, `runtime/` และ log ถูกสร้างใหม่ด้วย `Build.ps1`

## เอกสารโปรเจกต์

| เอกสาร | ใช้อ่านเรื่อง |
|---|---|
| [กติกาเกมปัจจุบัน](docs/GAME_DESIGN.md) | กติกาและค่าทดลองที่ใช้งานจริงครบทุกเฟส |
| [โครงสร้าง API และ Mermaid](docs/PROJECT_PLAN.md) | สถาปัตยกรรม คลาส API แผนภาพ Mermaid และคำสั่งทดสอบ |
| [คู่มือเพิ่มเนื้อหา](docs/ADDING_CONTENT.md) | ตัวอย่างเพิ่ม Item/Skill/Config โดยไม่ต้องแก้ UI/Controller |
| [อ้างอิง Class ทั้งหมด](docs/CLASS_REFERENCE.md) | รายชื่อคลาสและแผนภาพ OOP ฉบับสมบูรณ์ |
| [Checklist](docs/CHECKLIST.md) | แยกผลตรวจอัตโนมัติ, งานทดสอบด้วยมือที่ยังไม่ทำ และขอบเขตที่พักไว้ |
| [สถานะเฟส 0–7](docs/EXECUTION_STATUS.md) / [แผนเฟส](docs/PHASE_PLAN.md) | ผลตรวจจริงของแต่ละเฟสและนโยบายการทำงาน |
| [คู่มือ Playtest](docs/PLAYTEST_GUIDE.md) | วิธีใช้ `Play.vbs` และ `ReviewScenarios.vbs` เพื่อทดสอบด้วยมือ |
| [ภาพรวม](docs/PROJECT_BRIEF.md) / [การเปลี่ยนแผน](docs/PLAN_CHANGES.md) | ขอบเขตรุ่นส่งมอบและประวัติการเปลี่ยนแปลง |
| [อาร์ต/UI](docs/ART_GUIDE.md) / [วิชา OOP](docs/COURSE_SCOPE.md) | แนวทางภาพ ฟอนต์ และหลัก OOP จากโค้ดจริง |
| [James](docs/A_James.md) / [Jezz](docs/B_Jezz.md) / [Workflow](docs/TEAM_WORKFLOW.md) | ความรับผิดชอบ งานตรวจของทีม และขั้นตอน Git |

**หมายเหตุ Terminal Fallback:** Terminal frontend เดิมยังรันร่วมกับ core ได้ผ่าน `.\release\Play.cmd --cli --plain --size 120x40` หรือ `java -cp game.jar dungeon.Main --plain --size 120x40` แต่ต้องกด Enter ทุกคำสั่งและไม่มีแอนิเมชัน/ภาพ 3D ของ Swing
