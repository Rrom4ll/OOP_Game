# แผนพัฒนาแบบแบ่งเฟส (Phase 0–7) — OOP_Game

อัปเดต 5 ธันวาคม 2026 — ทำต่อเนื่องตามคำสั่งล่าสุดจนเสร็จ ตรวจสถานะจริงที่ [EXECUTION_STATUS.md](EXECUTION_STATUS.md) และกติกาที่ [GAME_DESIGN.md](GAME_DESIGN.md) ตารางขอบเขตด้านล่างเป็นแผน ไม่ใช่ผลตรวจผ่าน

## 1. กติกาการทำงานและเกตควบคุม

- **ผู้เขียนโค้ด (Antigravity `agy.exe` CLI เท่านั้น):** เขียนโค้ดเกมและโค้ดทดสอบในอนาคตทั้งหมดผ่าน CLI ห้ามใช้ GUI automation หรือควบคุมหน้าจอผู้ใช้
- **ผู้กำกับ (Codex):** คุมขอบเขตงาน, review diff, รัน build/tests, จัดการ Git และแพ็ก Playtest **ห้ามแอบเขียนโค้ดเกมแทน Antigravity** หาก CLI ล้มเหลวให้รายงานปัญหาจริงและหยุดเขียนโค้ด (งานเอกสาร/การตรวจทำต่อได้)
- **ข้อเสนอความรับผิดชอบการ Review (ไม่ใช่การอ้างว่าเป็นผู้เขียน):** James ตรวจโลก/แมพ/Controller/GUI/Packaging · Jezz ตรวจ Player/Enemy/Item/Skill/Combat/`RuleVerifier`
- **คำสั่งล่าสุดมีผลแทนเกตเดิม:** ผู้ใช้ให้ทำทุกเฟสต่อเองจนเสร็จ แต่ละเฟสต้อง review/build/tests ผ่านก่อนรวม integration และเดินหน้าต่อ ไม่รอ manual PASS; ห้ามอ้างว่าผู้ใช้ทดสอบผ่านแล้ว เมื่อเฟสสุดท้ายตรวจครบให้ publish main ปกติ ไม่ force push
- **การแก้บั๊กและการเตรียมงาน:** บั๊กจาก Playtest แก้บน phase branch เดิมแล้วตรวจและแพ็กใหม่ ส่วนงานเตรียมการปกติที่ย้อนกลับได้ทำได้เลยไม่ต้องถามซ้ำ

## 2. โครงสร้าง Git (Codex เป็นผู้ดำเนินการทั้งหมด)

> เอกสารนี้ไม่ได้สร้างหรือ push ref ใด ๆ ด้วยตนเอง และ **การมีอยู่ของ branch ไม่ได้แปลว่าฟีเจอร์นั้นเสร็จแล้ว**

- **`main` (`23c0d79`):** สายเสถียร ไม่ promote ฟีเจอร์ขึ้น `main` จนกว่าจะตรวจรวมครบใน Phase 7 ตามคำสั่งใหม่
- **`codex/roguelike-integration`:** สร้าง **จาก `main`** สำหรับเอกสาร/แผนงานนี้แล้ว ยังไม่มีงานแก้คบเพลิง Phase 0 ที่ยังไม่ผ่านการยอมรับ
- **`codex/torch-readability` (`531977c`):** มี commit งานแก้คบเพลิงพร้อมทดสอบแล้ว เมื่อผู้ใช้แจ้ง `PASS` ใน Phase 0 Codex จึง merge branch นี้เข้า `codex/roguelike-integration`
- **Phase branches (`codex/phase01-*` ถึง `codex/phase07-*`):** เตรียม refs ในเครื่องบนฐานแผนงาน สถานะ `NOT_STARTED`; จะ push เมื่อเริ่มเฟสนั้น ก่อนเขียนโค้ดต้อง fast-forward ref ที่ยังไม่ใช้ให้ตรงกับ integration ล่าสุดที่ผู้ใช้ยอมรับแล้ว จึงไม่ทำงานจากฐานเก่า
- **ข้อห้าม:** ห้าม `force push` และคง branch ทีม `feat/world-view` กับ `feat/player-combat` ไว้ครบถ้วน

## 3. ตารางสรุปเฟสและลำดับการพึ่งพา

สถานะ: `NOT_STARTED` → `DESIGN_PENDING` → `IN_DEVELOPMENT` → `CODEX_VERIFYING` → `WAITING_FOR_USER_TEST` → (`CHANGES_REQUESTED` หรือ `USER_ACCEPTED`) → `PROMOTED_TO_MAIN` (หลัง Phase 7)

ลำดับ: `main (23c0d79)` → `codex/roguelike-integration` (docs) ← merge `Phase 0 (PASS)` → `Phase 1` → `Phase 2` → `Phase 3` → `Phase 4` → `Phase 5` → `Phase 6` → `Phase 7` → `main`

| เฟส | Branch (Codex จัดการ) | สถานะ | พึ่งพา | สิ่งที่ส่งมอบหลัก | โฟลเดอร์ Playtest |
|---|---|---|---|---|---|
| **0** | `codex/torch-readability` | `WAITING_FOR_USER_TEST` | `main` (`23c0d79`) | งานแก้ภาพคบเพลิง commit `531977c` พร้อมแพ็กเกจทดสอบแล้ว | `P0-Torch-531977c` *(READY)* |
| **1** | `codex/phase01-levelup-cards` | `NOT_STARTED` | P0 `USER_ACCEPTED` | การ์ดรางวัลสถานะตอนเลเวลอัป (Core + GUI), rarity 4 ระดับ, คิวหลายเลเวล | `P1-LevelUpCards-<commit>` |
| **2** | `codex/phase02-equipment-status-chests` | `NOT_STARTED` | P1 `USER_ACCEPTED` | หีบหน้าตาเหมือนกัน 2 ประเภทชั่วคราว (อุปกรณ์แดง / สถานะเขียว) + ขยายคลังอุปกรณ์ | `P2-EquipStatusChests-<commit>` |
| **3** | `codex/phase03-skill-pools` | `NOT_STARTED` | P2 `USER_ACCEPTED` | สกิลสุ่มสายเลเวล (WP) + หีบสกิลฟ้า (รวมสกิลพิเศษ, ฟรี WP) + ซ้ำอัป +50% Base | `P3-SkillPools-<commit>` |
| **4** | `codex/phase04-enemy-turns` | `NOT_STARTED` | P3 `USER_ACCEPTED` | มอนไล่ตามจำกัดระยะ, `A`/`D` เสียเทิร์น, ไม่มี `S`, ยามไม่เดิน, รวม enemy phase | `P4-EnemyTurns-<commit>` |
| **5** | `codex/phase05-random-dungeons` | `NOT_STARTED` | P4 `USER_ACCEPTED` | สุ่มทั้งผังและขนาด, seed, Map scaling, การันตี Copper→Silver→Iron→Stairs | `P5-RandomDungeons-<commit>` |
| **6** | `codex/phase06-risk-reward` | `NOT_STARTED` | P5 `USER_ACCEPTED` | ห้อง Elite/ต้องสาปแบบข้ามได้ (รางวัลจากหีบ 3 ประเภทเดิม, Defer Relic) + สมดุล | `P6-RiskReward-<commit>` |
| **7** | `codex/phase07-release` | `NOT_STARTED` | P6 `USER_ACCEPTED` | Regression หลาย seed, UI/ฟอนต์/ประสิทธิภาพ, อัปเดตเอกสาร/OOP, Release → `main` | `P7-Release-<commit>` |

## 4. ขอบเขตและเกณฑ์ผ่านแต่ละเฟส

### Phase 0 — `codex/torch-readability` (`WAITING_FOR_USER_TEST`)
- **ข้อเท็จจริงที่ยืนยันแล้ว:** code commit `531977cc0cb03f4b60cb491c75890fa1b853e543` (`531977c`) แพ็กพร้อมที่ `C:/Users/jemss/Documents/OOP-Game-Playtests/P0-Torch-531977c` (`game.jar` SHA256: `1437339C5A806CCA6209AFB6E1210E417DB468F81C04E9F47B37671390988627`) มี `Play.vbs`, `Play.cmd`, `runtime/`, `TEST-THIS.txt`, `RESULT.txt`, `BUILD-INFO.txt/json`
- **ผลตรวจอัตโนมัติ (Codex):** ผ่าน `616` Rule + `318` Swing + `181` Mana/Skill checks และ `202` monster frames (shrink 0 ครั้ง); เส้นทางปกติ `W W W A W D W A` → `(2,17)` WEST (HP เต็ม) และเส้นทางดูระยะไกล `(2,5)`/`(4,5)` WEST ยืนยันใน core แล้วโดยไม่สู้/ไม่ใช้กุญแจ
- **Review เสนอ / โค้ด:** James ตรวจ `SceneRenderer`/`WallTorch` · Jezz ตรวจไม่กระทบ combat/inventory/skill · Antigravity แก้เฉพาะกรณีผู้ใช้รายงานบั๊ก
- **เกณฑ์ผ่าน:** ผู้ใช้ทดสอบตาม [PLAYTEST_GUIDE.md](PLAYTEST_GUIDE.md) และแจ้ง `PASS` → Codex merge `codex/torch-readability` เข้า `codex/roguelike-integration`

### Phase 1 — `codex/phase01-levelup-cards` (`NOT_STARTED`)
- **ขอบเขต (Core + GUI พร้อมกัน):** โมเดลรางวัลสถานะ (Max HP/ฟื้น HP/Max Mana/ฟื้น Mana/ATK/DEF/EXP), ลดโบนัสเลเวลอัตโนมัติ, หน้าการ์ดคว่ำ 3 ใบเหมือนกัน เปิด **ทีละใบ**, แสดงสี rarity ขาว/ฟ้า/ม่วง/แดง (พร้อมเอฟเฟกต์ Legendary แดง) **หลังเปิดเท่านั้น**, เลือก 1 ใบ (ไม่ reroll/รับซ้ำ), คิวหลายเลเวล และหยุดเทิร์นระหว่างเลือก (การ์ดเป็นรางวัล ไม่ใช่การ์ดต่อสู้)
- **Review เสนอ / โค้ด / ตรวจ:** James ตรวจ overlay/แอนิเมชัน/ไม่สปอยล์ rarity · Jezz ตรวจโมเดลสถานะ/คิว/ATK-DEF แยกจากอุปกรณ์ · Antigravity เขียนโค้ด+scenario การันตีครบ 4 rarity และคิวหลายเลเวล · Codex ตรวจ diff, `Build.ps1` และแพ็ก Playtest
- **เกณฑ์ผ่าน:** ชุดตรวจผ่าน + ผู้ใช้ยืนยัน flow เปิดทีละใบ, สี 4 ระดับ, คิวหลายเลเวล, หยุดโลก และแจ้ง `PASS`

### Phase 2 — `codex/phase02-equipment-status-chests` (`NOT_STARTED`)
- **ขอบเขต:** หีบบนโลกหน้าตาภายนอกเหมือนกัน (เปิดครั้งเดียว, สุ่มคงเดิมในรอบ), เอฟเฟกต์เปิดหีบ **แดง (อุปกรณ์: อาวุธ+เกราะ)** และ **เขียว (สถานะ)** แยกขาดจากสีขอบ rarity, ใช้ UI การ์ดจาก Phase 1, ขยายคลังอาวุธ/เกราะ, เทียบค่าก่อนเก็บเข้ากระเป๋า **หมายเหตุ:** เฟสนี้มีหีบ 2 ประเภทชั่วคราว ยังไม่สมบูรณ์จนกว่า Phase 3 จะเพิ่มหีบสกิล
- **Review เสนอ / โค้ด / ตรวจ:** James ตรวจภาพหีบและสีสองระบบ · Jezz ตรวจคลังอุปกรณ์/Equip/สถานะหีบ · Antigravity เขียนโค้ด+scenario หีบแดง/เขียวหลาย rarity · Codex ตรวจ diff, `Build.ps1` และแพ็ก Playtest
- **เกณฑ์ผ่าน:** ชุดตรวจผ่าน + ผู้ใช้ยืนยันหีบ 2 ประเภท, สีเปิดหีบไม่ปนกับขอบ rarity, อาวุธ/เกราะใช้งานถูกต้อง และแจ้ง `PASS`

### Phase 3 — `codex/phase03-skill-pools` (`NOT_STARTED`)
- **ขอบเขต:** สายเลเวลอัปสุ่มสกิลจาก pool ปกติเข้ารายการและจ่าย **WP** เพื่อเรียน; หีบสกิลเปิดสี **ฟ้า** สุ่มจาก **ทุกสกิล** (ปกติ + พิเศษเฉพาะหีบ) เรียนใช้ทันที **ไม่เสีย WP** (ค่า Mana ตอนกดใช้ยังคงแยก); การ์ดสกิลซ้ำอัปสกิลเดิม **+50% Base** (เช่น 10→15→20) ไม่เพิ่มช่องใหม่; ครบหีบ 3 ประเภท
- **Review เสนอ / โค้ด / ตรวจ:** James ตรวจเอฟเฟกต์หีบฟ้า/หน้า Skill/แสดงค่าก่อน-หลัง · Jezz ตรวจแยก 2 pool (สกิลพิเศษไม่หลุดเข้าสายเลเวล)/WP/สูตรอัปซ้ำ · Antigravity เขียนโค้ด+scenario ครบทั้ง 2 เส้นทาง, สกิลซ้ำ และหีบ 3 ประเภท · Codex ตรวจ diff, `Build.ps1` และแพ็ก Playtest
- **เกณฑ์ผ่าน:** ชุดตรวจผ่าน + ผู้ใช้ทดสอบสาย WP, หีบสกิลฟ้า, สกิลซ้ำ และหีบ 3 ประเภทครบ แล้วแจ้ง `PASS`

### Phase 4 — `codex/phase04-enemy-turns` (`NOT_STARTED`)
- **ขอบเขต:** AI ไล่ตามจำกัดระยะหลัง OOP interface (BFS 4 ทิศ), `A`/`D` เสียเทิร์น, **ไม่มีปุ่ม `S` ถอยหลัง** ชดเชยด้วยความเร็วมอนที่ช้าลง/ท่าง้างเตือน; หลุดระยะแล้วหยุดนิ่งไม่รีเซ็ต HP/รางวัล; ยาม Silver/Iron ไม่เดิน; รวมระบบสวนเดิมกับ enemy phase เพื่อห้ามตีเบิ้ลและห้ามเดินประชิดพร้อมตี; เปิดเมนู/การ์ดหยุดเทิร์น *(ค่าตรวจจับ 4 / leash 6 / เดิน 1 ช่องต่อ 2 เทิร์น เป็นเพียงข้อเสนอตั้งต้น ยังไม่อนุมัติสมดุล)*
- **Review เสนอ / โค้ด / ตรวจ:** James ตรวจ snapshot/animation มอนหลายตัว/ท่าง้าง/freeze · Jezz ตรวจ AI polymorphism/LOS/leash/unified combat · Antigravity เขียนโค้ด+scenario ไล่/ยาม/หนี `W/A/D` · Codex ตรวจ diff, ชุดตรวจ AI/turn และแพ็ก Playtest
- **เกณฑ์ผ่าน:** ชุดตรวจผ่าน + ผู้ใช้ยืนยันจังหวะหนี `W/A/D`, ยามไม่เดิน, ไม่ตีเบิ้ล, เมนูหยุดโลก และแจ้ง `PASS`

### Phase 5 — `codex/phase05-random-dungeons` (`NOT_STARTED`)
- **ขอบเขต:** สุ่มทั้ง **ผังและขนาด** *(ชุดขนาดมีขอบเขต เช่น เล็ก/กลาง/ใหญ่ ยังเป็นข้อเสนอเบื้องต้น)*; ปรับ `DungeonMap` เป็นขนาด/จุดเริ่ม/บันได/seed รายรอบ; Map overlay ปรับสเกลพอดีจอ; การันตี `Copper→Silver→Iron→Stairs` กุญแจก่อนประตูและไม่ bypass; ผูกยาม/leash กับตำแหน่งที่สุ่มจริง; จุดเริ่มปลอดภัย; ความหนาแน่นมอน/หีบ/ของสัมพันธ์กับขนาดแมพ; เก็บผัง 35×25 เดิมไว้เฉพาะ regression tests (production รันสุ่ม)
- **Review เสนอ / โค้ด / ตรวจ:** James ตรวจ generator/seed/Map scaling · Jezz ตรวจความหนาแน่น/จุดเกิดปลอดภัย/regression เดิม · Antigravity เขียน generator+validator+invariant tests · Codex รัน fixed seed corpus + random smoke tests และแพ็ก Playtest
- **เกณฑ์ผ่าน:** Invariant/smoke tests ผ่าน + ผู้ใช้เล่นจบเต็มรอบทั้งขนาดเล็ก กลาง และใหญ่ แล้วแจ้ง `PASS`

### Phase 6 — `codex/phase06-risk-reward` (`NOT_STARTED`)
- **ขอบเขต:** ห้อง Elite และห้อง/หีบต้องสาปแบบ **เลือกข้ามได้** แสดงความเสี่ยงชัดเจนก่อนรับ และให้รางวัลคุณภาพสูงขึ้นจาก **หีบ 3 ประเภทที่มีอยู่เดิม** (**Relic ยัง DEFERRED**); ปรับสมดุล HP/Mana/WP/EXP/DEF และทางหนี `W/A/D`; ตาย/Restart ล้างความก้าวหน้าของรอบทั้งหมด
- **Review เสนอ / โค้ด / ตรวจ:** James ตรวจตำแหน่งไม่ขวางทางหลักและป้ายเตือนความเสี่ยง · Jezz ตรวจสมดุลต่อสู้/DEF/permadeath · Antigravity เขียนโค้ด+seed ห้องเสี่ยง · Codex ตรวจ diff, ชุดตรวจ และแพ็ก Playtest
- **เกณฑ์ผ่าน:** ชุดตรวจผ่าน + ผู้ใช้ยืนยันความชัดเจนของความเสี่ยง/รางวัล, สมดุลรอบเล่น, permadeath และแจ้ง `PASS`

### Phase 7 — `codex/phase07-release` (`NOT_STARTED`)
- **ขอบเขต:** Regression เต็มระบบ + ทดสอบหลาย seed, ตรวจความชัดของ UI/ฟอนต์/DPI scaling (`1024×720` และจอใหญ่)/เฟรมเรต, อัปเดต `GAME_DESIGN`, `PROJECT_PLAN` (API/คลาส), `CHECKLIST`, `README` และแผนภาพ OOP, สร้าง Portable Windows Release และ **promote `main` หลังตรวจรวมครบตามคำสั่งล่าสุด**
- **Review เสนอ / โค้ด / ตรวจ:** James ตรวจ GUI/Packaging/diagram ฝั่งโลก · Jezz ตรวจกติกา/API/diagram ฝั่ง combat-item · Antigravity เก็บตกบั๊กที่พบ · Codex รัน clean build, multi-seed checks, แพ็ก Playtest และ promote `main` หลัง `PASS`
- **เกณฑ์ผ่าน:** Clean build/regression/เอกสารครบ + ผู้ใช้เล่นเต็มรอบหลายครั้งจาก Portable Release และแจ้ง `PASS`

## 5. ประเด็นออกแบบที่ยังไม่สรุป (Pre-coding Design Tasks)

หัวข้อต่อไปนี้เป็นรายการที่แผนเดิมเว้นไว้ ปัจจุบันผู้ใช้อนุญาตให้ใช้ค่าทดลองที่ปรับได้และทำต่อเนื่อง ต้องบันทึกค่าจริงใน GAME_DESIGN และ config โดยไม่อ้างว่าเป็นตัวเลขที่ผู้ใช้เลือก:

- **Phase 1:** ตัวเลขโบนัสเลเวลอัตโนมัติที่ลดแล้ว · การ์ด Max HP/Max Mana ฟื้นค่าปัจจุบันด้วยหรือไม่ · กติการวมและปัดเศษ/เก็บเศษของโบนัส EXP · นิยามการซ้ำในชุด 3 ใบและการกรองการ์ดฟื้นเมื่อค่าเต็ม
- **Phase 2 / 3 / 4:** จังหวะ world turn ของการเปิดหีบ, ใช้ยา, Equip/Unequip, Cast และเงื่อนไข Learn Skill (เรียนขณะถูกไล่ได้หรือไม่)
- **Phase 3:** จำนวนสกิลสายเลเวลที่สุ่มต่อครั้งและการคงอยู่/แทนที่รายการที่ยังไม่จ่าย WP · การปัดเศษครึ่งหน่วยของ +50% Base และความหมายของ Base เมื่อการ์ดต่าง rarity · หีบสกิลข้ามเงื่อนไขเลเวลทั้งหมดหรือไม่
- **Phase 4:** ตัวเลขจังหวะ AI สุดท้าย (ระยะตรวจจับ, leash, ความเร็วเดิน 1 ช่อง/2 เทิร์น, ระยะเวลาท่าง้าง windup)
- **Phase 5 / 6:** ขอบเขตขนาดแผนที่ขั้นต่ำ-สูงสุด, โอกาสออกของ rarity/หีบ, ความหนาแน่นมอน/ทรัพยากรตามขนาด และตัวเลขความเสี่ยง-รางวัลของห้อง Elite/ต้องสาป
