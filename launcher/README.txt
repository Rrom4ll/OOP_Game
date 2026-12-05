===============================================================================
FLOOR 1: THE SUNKEN WARD (Swing v2 — Release)
===============================================================================

HOW TO PLAY (Windows - No Java Installation Required)
-----------------------------------------------------
This folder includes a self-contained Java runtime in runtime\.
No separate Java installation is required, and you may move this folder
anywhere (paths with spaces, Thai characters, and "!" are supported).

  Play.vbs              Recommended: starts a normal random Floor 1 run
                        (no terminal window, minimal HUD, no debug UI)
  Play.cmd              Starts normal gameplay, or accepts CLI flags below
  ReviewScenarios.vbs   Separate launcher for deterministic review scenarios
                        (card rarities/queue, 3 chest types, duplicate Surge,
                        pursuit+guard, risk rooms, seeded Small/Medium/Large)
  ReviewScenarios.cmd   CLI/batch entry for the Review Scenario Launcher

Optional CLI flags (via Play.cmd or ReviewScenarios.cmd):
  --seed <long>             Replay a specific deterministic seed
  --map-size small|medium|large   Force procedural size (25x19 / 35x25 / 45x31)
  --scenario <id>           Launch a specific deterministic review scenario
  --list-scenarios          Print all available review scenario IDs
  --fixed-map               Use the deterministic 35x25 regression map fixture
  --cli --plain             Run the legacy Terminal fallback frontend

The window is resizable (default up to 1440x900 when screen space allows;
usable at 1024x720). The in-game interface is in English.
Scope: Floor 1 only (Relics, Floor 2, save/load, shop, multiplayer not included).

If the game fails to start, check launch-error.log in this folder.
Bundled pixel font: Pixelify Sans (SIL Open Font License, see OFL.txt).

CONTROLS (Immediate keys - no Enter required)
---------------------------------------------
  W        Move forward / Attack adjacent Goblin (or engage dormant Elite) /
           Unlock door / Open adjacent chest
  A / D    Turn left / Turn right 90 degrees (costs 1 world turn; no S retreat)
  E        Open Skill overlay (view details, learn offered skills with WP, Use)
  I        Open Inventory overlay (arrows select, 1-9 or Enter equip/drink, Esc/0 close)
  M        Toggle Minimal Map overlay (scales to 25x19, 35x25, 45x31; M/Esc close)
  F3       Toggle Log overlay (always displays current Run Seed & map size)
  1/2/3    Reveal reward cards one-by-one, then select 1 and press Enter to confirm
  Y / N    Confirm (Pay & Open) or Leave in Cursed Chest prompt (Enter / Esc also work)
  Esc      Close current overlay, leave Cursed Chest, or open/close Pause menu
           (cannot dismiss mandatory reward selection)
  R        Restart run (on Victory or Game Over, or via Pause -> Restart)
  Q        Quit cleanly

GAMEPLAY SUMMARY
----------------
- Random Floor 1: Each normal run generates a validated random layout and size
  (Small 25x19, Medium 35x25, or Large 45x31) with guaranteed progression:
  Iron Sword & Leather Armor early, Copper -> Silver -> Iron Keys & Doors -> Stairs.
- World Turns & AI: Moving, turning, attacking, unlocking doors, equipping,
  drinking potions, casting Surge, and opening chests each advance 1 world turn.
  Menus and failed actions cost 0 turns. Pursuer Goblins move at most 1 tile per
  2 turns, telegraph WINDUP before striking, and stop in place outside leash (6).
  Silver/Iron Door Guards stay anchored at their posts.
- Level-Up Cards: Leveling grants small automatic growth (+1 Max HP, +1 Max Mana,
  +1 WP) plus a 3-card status reward (reveal 1-by-1, choose 1, confirm).
- World Chests: Closed chests look identical. Opening reveals Red (Equipment),
  Green (Status), or Blue (Skill) separately from White/Blue/Purple/Red card rarity.
  Duplicate skill cards upgrade the existing skill by +50% of the card's base.
- Optional Risks: Cursed Chests show exact HP/Mana cost and Improved rarity
  guarantee before paying (Leave costs 0 turns/resources). Elite Goblins stay
  dormant until voluntarily attacked ("Attack to engage") and guard sealed Elite Chests.

-------------------------------------------------------------------------------
คู่มือเริ่มเล่นแบบย่อ (ภาษาไทย)
-------------------------------------------------------------------------------
ไม่ต้องติดตั้ง Java เพิ่ม — โฟลเดอร์นี้มี Java Runtime ขนาดเล็กมาพร้อมใน runtime\
สามารถย้ายโฟลเดอร์เกมไปไว้ที่ใดก็ได้ (รองรับช่องว่าง ภาษาไทย และเครื่องหมาย !)

1. วิธีเปิดเกม:
   - ดับเบิลคลิก Play.vbs เพื่อเปิดเกมรอบสุ่มปกติ (ไม่มีหน้าต่างคำสั่งและไม่มีปุ่ม debug)
   - ดับเบิลคลิก ReviewScenarios.vbs เพื่อเปิดหน้าเลือกฉากทดสอบแยกต่างหาก (การ์ดครบ 4 rarity,
     หีบ 3 ประเภท, สกิลซ้ำ Surge, มอนไล่ตาม+ยาม, ห้องเสี่ยง/Elite และแมพเล็ก/กลาง/ใหญ่ตาม seed)
   - หรือใช้ Play.cmd / ReviewScenarios.cmd พร้อมแฟล็ก --seed, --scenario, --map-size
   - ตัวเกมมีเฉพาะชั้นที่ 1 (Floor 1); หากเปิดไม่สำเร็จให้ดู launch-error.log

2. ปุ่มบังคับ (กดได้ทันที ไม่ต้อง Enter):
   - W       : เดินหน้า / โจมตีมอนติดกัน (หรือตี Elite เพื่อเริ่มสู้) / ไขประตู / เปิดหีบ
   - A / D   : หันซ้าย / หันขวา 90 องศา (กิน 1 เทิร์นโลก; ไม่มีปุ่ม S ถอยหลัง)
   - E       : เปิดหน้า Skill (ดูรายละเอียด, เรียนด้วย WP, กด Use ใช้สกิล)
   - I       : เปิดกระเป๋า (ลูกศรเลือก, กด 1-9 หรือ Enter เพื่อ Equip/ดื่มยา, 0/Esc ปิด)
   - M       : เปิด/ปิดแผนที่ส่วนที่สำรวจแล้ว (ปรับขนาดอัตโนมัติตาม 25x19 / 35x25 / 45x31)
   - F3      : เปิด/ปิด Log (แสดง Seed และขนาดแผนที่ที่หัวหน้าต่างเสมอ)
   - 1/2/3   : เปิดการ์ดรางวัลทีละใบ เมื่อเปิดครบจึงเลือก 1 ใบแล้วกด Enter ยืนยัน
   - Enter/Y : ยืนยันจ่ายคำสาปในหน้าต่าง Cursed Chest (Esc/N เพื่อออกโดยไม่เสียค่าใช้จ่าย)
   - Esc     : ปิดหน้าต่างย่อย หรือเปิดเมนู Pause (ไม่สามารถปิดหน้ารับรางวัลบังคับ)
   - R / Q   : เริ่มรอบใหม่ที่หน้าชนะ/แพ้ (R) หรือออกจากเกม (Q)
