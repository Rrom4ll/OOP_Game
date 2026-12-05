# OOP_Game — The Sunken Ward (Endless Swing v2)

เกม Java OOP มุมมอง First-Person ASCII เปิดใน Java Swing กดเดิน/หันได้ทันทีโดยไม่ต้อง Enter สุ่มผังทุกชั้นและเพิ่มขนาดตามชั้น ลงต่อเรื่อย ๆ จนตาย เน้นการเลือกบิลด์ระหว่างรอบ

งานใหม่อยู่ branch `codex/endless-progression` พัฒนาต่อจาก `5902692` และรวมงานเสียงของเพื่อนจาก main `4eab0cf` แล้ว ดู [แผน/สถานะ](docs/ENDLESS_PLAN.md)

## เล่นและสร้างรุ่น

ผู้เล่นเปิด `Play.vbs` ใน portable packet ได้เลย ไม่ต้องติดตั้ง Java เลือก `ReviewScenarios.vbs` → `New Skills, Gear & Enemy Roles` เพื่อลองเนื้อหาใหม่โดยตรง

ผู้พัฒนาใช้ JDK 21+ แบบเต็ม จาก root ของ Java repo นี้:

```powershell
.\Build.ps1 -VerifyAll
.\release\Play.vbs
.\release\Play.cmd --seed K7MP4X9R
.\release\Play.cmd --scenario tactical-loadout
```

หรือใช้ `scripts/test/Verify.ps1` สร้าง `game.jar`, `release/` พร้อม runtime และรัน 16 suites แบบ fail-fast Root Build.ps1 ยังเป็นคำสั่งเดิม ส่วน implementation อยู่ `scripts/build/`

## กติกาปัจจุบัน

- F1 ไม่มีกุญแจ/ประตูล็อก; F2 สูงสุด Copper; F3 Copper→Silver; F4+ Copper→Silver→Iron มีโอกาสล็อกสั้นลง ความยากตามความลึก
- ลงชั้นเก็บ HP/Mana/EXP/ของ/สกิล/บัฟ/ช่องเดิม ไม่ฮีลฟรี ตายแล้วล้างรอบ ไม่มีพลังถาวรหลังตาย
- การ์ดสามใบ เปิดทีละใบแล้วเลือกหนึ่ง; rarity ตามเลเวล L1 = 90/9/0.9/0.1%, L20+ = 72/20/7/1% ไม่ reroll เพราะ pool เล็ก
- **ดองหีบได้ ใช้เลเวลตอนเปิด** หีบสามประเภทเปิดครั้งเดียวและเก็บ offer: Equipment แดง, Skill ฟ้า, Status เขียว ส่วนสีขอบการ์ดคือ rarity แสดงหลังเปิดเท่านั้น
- สกิลเริ่มหนึ่งช่อง เพิ่มผ่านการ์ดทีละช่องสูงสุดสี่; regular สุ่มเสนอเมื่อเลเวลขึ้นและจ่าย WP, หีบเรียนฟรีจากทุก pool, ซ้ำเพิ่มครึ่ง incoming Base แบบไม่ทบต้น
- สกิล Surge/Cleave/Brace/Frost Bind/Fire Bolt/Life Drain, อุปกรณ์แปดแบบ, iLv แยก rarity, Mana tradeoff, Bomb/Antidote และมอน Goblin/Guard/Archer/Brute/Crawler/Mage
- Enemy phase เดียว: เดิน/หัน/ตี/ใช้ของเสียเทิร์น เมนูฟรี; มอนมี leash/windup ห้ามเดินและตีซ้อน ยามประตูไม่เดิน Elite/หีบต้องสาปเป็นทางเลือก; หีบเสี่ยงเพิ่ม odds แบบจำกัด **ไม่มี default Rare guarantee**
- Pixelify Sans + ตัวเลข monospace หนา, คบเพลิงขยับ, มอนขยายต่อเนื่อง, Minimal HUD/Map, ไม่มี F1 Help

## ปุ่ม

| ปุ่ม | ทำอะไร |
|---|---|
| W / A / D | เดิน/ตี/เปิด หรือหัน 90°; ไม่มี S |
| E | Skills: อ่าน/เรียน/ใช้; เลือก Learned แล้วกดช่อง 1–4 เพื่อเปลี่ยนตอนปลอดภัย |
| I | Inventory: ลูกศรเลือก, Enter หรือเลขเพื่อใส่/ถอด/ใช้ |
| M / F3 | Map / Log (seed อยู่ใน Log) |
| 1 / 2 / 3, Enter | เปิดการ์ด เลือก และยืนยัน |
| Esc | ปิดหน้าต่าง/Pause; ข้ามเลเวลอัปปัจจุบัน หรือเก็บรางวัลหีบไว้เลือกภายหลัง |
| M / Left / Right ใน Pause | Mute/Unmute และลด/เพิ่มเสียง |
| R / Q | เริ่มรอบใหม่หลังตาย / ออก |

## โฟลเดอร์

`src/dungeon` core Java; `src/dungeon/swing` GUI/animation; `resources/art/items` ภาพไอเทมเฉพาะชนิด; `resources/fonts` ฟอนต์/ใบอนุญาต; `resources/audio` เสียง WAV; `test` verification/fixtures; `scripts/build`, `scripts/launch`, `scripts/test`, `scripts/playtest`; `docs` คู่มือปัจจุบันและ `docs/history` ประวัติ P7

`build/`, `release/`, JAR/runtime/ZIP และ `supervision/` เป็นผลสร้าง ไม่ commit งานนี้ไม่เกี่ยวกับ Unity repo `OOP223-game`

แมพ: F1–2 17×13 → F3–4 25×19 → F5–8 35×25 → F9+ 45×31; Seed แสดงเป็นรหัส 8 ตัวใน F3/หน้าจอตาย ใช้รหัสเดิมกับรุ่นและค่าตั้งเดียวกันเพื่อเล่นซ้ำ

## อ่านต่อ

[กติกาและค่าทดลอง](docs/GAME_DESIGN.md) · [โครงสร้าง/แผนภาพ](docs/PROJECT_PLAN.md) · [เพิ่มเนื้อหา](docs/ADDING_CONTENT.md) · [Checklist](docs/CHECKLIST.md) · [สถานะการตรวจ](docs/EXECUTION_STATUS.md) · [ให้ผู้ใช้ลอง](docs/PLAYTEST_GUIDE.md) · [ทำงานร่วมกัน](docs/TEAM_WORKFLOW.md)

ผลอัตโนมัติไม่เท่ากับผู้ใช้ทดสอบผ่าน บอทสิบชั้นใช้ค่าสถานะทดสอบสูงเพื่อตรวจเส้นทาง ยังรอปรับ balance จากการเล่นจริง รวมเสียงของเพื่อนจาก main แล้ว; Relic/save/shop/multiplayer ยังพักไว้

`--fixed-map` และ review map-small/medium/large เป็น fixture สามประตูที่จบด่านเพื่อรักษา regression เดิม Normal Play เป็น endless พร้อม pool ใหม่; Terminal fallback เปิดผ่าน `Play.cmd --cli --plain`

เสียง: มี ambience และ effects ตาม animation beats, ปรับเสียง/Mute ใน Pause ได้; เปิดหีบใช้ door.wav เมื่อไม่มี chest-open.wav สกิลใหม่ใช้ magic cue เดิมร่วมกัน ดู resources/audio/README.md

รุ่นถัดจาก 2ecd7fb: ปุ่ม 1–4 ใช้สกิลบนหน้าเกม, กระเป๋าเริ่ม 3/3/5 ซ้อนของใช้ 3 ไม่รวมของสวม/กุญแจ, Capacity cards อยู่ Status และโตได้เรื่อย ๆ; Esc ข้ามเลเวลอัปหรือเก็บชุดการ์ดหีบไว้กลับมาเลือก หีบที่รับแล้วหายและเดินผ่านได้
