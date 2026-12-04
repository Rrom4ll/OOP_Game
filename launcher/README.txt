===============================================================================
FLOOR 1: THE SUNKEN WARD
===============================================================================

HOW TO PLAY (Windows - No JDK Required)
---------------------------------------
This folder includes a self-contained Java runtime in runtime\.
No separate Java installation is required, and you may move this folder
anywhere (paths with spaces, Thai characters, and "!" are supported).

  Play.vbs    Recommended: starts the game window without opening a terminal
  Play.cmd    Starts the game window via the bundled launcher

The window is resizable (default up to 1440x900 when screen space allows;
usable at 1024x720). The in-game interface is in English.
Scope: Floor 1 only.

If the game fails to start, check launch-error.log in this folder.
Bundled pixel font: Pixelify Sans (SIL Open Font License, see OFL.txt).

CONTROLS (Immediate keys - no Enter required)
---------------------------------------------
  W        Move forward one tile / Attack adjacent Goblin / Unlock door
  A / D    Turn left / Turn right 90 degrees
  I        Open Inventory overlay
             - Arrow keys select an item to read its details and stats
             - Number keys 1-9 or the clickable Equip/Use button equip/use it
             - 0 or Esc closes Inventory
  M        Toggle Map overlay (discovered terrain and player position)
             - M, 0, or Esc closes the map
  F3       Toggle Log / Message History overlay
  Esc      Close the current overlay, or open/close the Pause menu
  Q        Quit
  R        Restart Floor 1 (on Victory or Game Over, or via Pause -> Restart)

GAMEPLAY RULES
--------------
- Goal: Explore Floor 1, unlock the Copper, Silver, and Iron doors in order,
  and reach the stairs down at (28, 3).
- Combat: Face a Goblin and press W to strike once. You stay in your tile even
  if the Goblin is defeated. Surviving Goblins counterattack once.
- Equipment: You start empty-handed. Picked-up weapons and armor go to your
  inventory; open Inventory (I) to equip them.
- Potions: Restore up to 10 HP when below Max HP. Potions are not consumed at
  full HP.
- Leveling: Defeating Goblins grants 5 EXP. Level-up increases Max HP by +5
  and Base ATK by +1, while current HP stays unchanged.

-------------------------------------------------------------------------------
คู่มือเริ่มเล่นแบบย่อ (ภาษาไทย)
-------------------------------------------------------------------------------
ไม่ต้องติดตั้ง JDK เพิ่ม — โฟลเดอร์นี้มี Java Runtime ขนาดเล็กมาพร้อมใน runtime\
สามารถย้ายโฟลเดอร์เกมไปไว้ที่ใดก็ได้ (รองรับช่องว่าง ภาษาไทย และเครื่องหมาย !)

1. วิธีเปิดเกม:
   - ดับเบิลคลิก Play.vbs เพื่อเปิดหน้าต่างเกมทันทีโดยไม่มีหน้าต่างคำสั่งค้าง
   - หรือดับเบิลคลิก Play.cmd เพื่อเปิดเกมผ่านสคริปต์ตัวเปิด
   - หน้าต่างเกมปรับขนาดได้ (รองรับ 1024x720 ถึง 1440x900) เมนูในเกมเป็นภาษาอังกฤษ
     และตัวเกมมีเฉพาะชั้นที่ 1 (Floor 1)
   - หากเปิดเกมไม่สำเร็จ ให้ตรวจสอบไฟล์ launch-error.log ในโฟลเดอร์เดียวกัน

2. ปุ่มบังคับ (กดได้ทันที ไม่ต้องกด Enter):
   - W       : เดินไปข้างหน้า 1 ช่อง / โจมตีมอนข้างหน้า / ใช้กุญแจเปิดประตู
   - A / D   : หันซ้าย / หันขวา 90 องศา
   - I       : เปิดกระเป๋า (ใช้ลูกศรเลือกดูรายละเอียดและค่าสถานะ กด 1-9 หรือคลิก
               ปุ่ม Equip/Use เพื่อสวมใส่หรือใช้ยา กด 0 หรือ Esc เพื่อปิด)
   - M       : เปิด/ปิดแผนที่เฉพาะส่วนที่สำรวจแล้ว (กด M, 0 หรือ Esc เพื่อปิด)
   - F3      : เปิด/ปิดบันทึกข้อความย้อนหลัง (Log)
   - Esc     : ปิดหน้าต่างที่เปิดอยู่ หรือเปิด/ปิดเมนูพักเกม (Pause)
   - Q       : ออกจากเกม
   - R       : เริ่มชั้นที่ 1 ใหม่ (เมื่อชนะ/แพ้ หรือกด Restart ในเมนูพักเกม)
