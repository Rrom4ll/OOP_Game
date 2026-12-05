> Historical P7 snapshot — superseded by [current rules](../GAME_DESIGN.md).

# คู่มือทดสอบเล่นจริง (Playtest Guide — Phase 0–7)

อัปเดต 5 ธันวาคม 2026 — ใช้คู่กับ [PHASE_PLAN.md](../PHASE_PLAN.md) และ [EXECUTION_STATUS.md](../EXECUTION_STATUS.md) **ห้ามติ๊กว่าผลทดสอบด้วยมือของผู้ใช้ผ่านจนกว่าผู้ใช้จะรายงานเอง**

## 1. กติกาและโครงสร้างแพ็กเกจ Playtest

- **ไม่ต้องติดตั้ง Java หรือสลับ Git:** Codex แพ็กตัวเกมพกพาไว้ที่ `C:/Users/jemss/Documents/OOP-Game-Playtests/P<n>-<name>-<code-commit>` และ **เก็บรักษาโฟลเดอร์เก่าไว้เสมอ**
- **ไฟล์ในแพ็กเกจรุ่นสุดท้าย:** `Play.vbs` (รอบสุ่มปกติ ไม่มี debug UI), `Play.cmd`, `ReviewScenarios.vbs` (หน้าเลือกฉากทดสอบแยกต่างหาก), `ReviewScenarios.cmd`, `runtime/`, `game.jar`, `OFL.txt`, `README.txt`, `TEST-THIS.txt`, `RESULT.txt`, `BUILD-INFO`
- **นโยบายล่าสุด:** พัฒนาและตรวจอัตโนมัติครบทุกเฟสโดยไม่หยุดรอ manual PASS รายเฟส แต่การทดสอบเล่นด้วยมือยังแนะนำและยังไม่ได้ดำเนินการจนกว่าจะมีรายงานจริง

## 2. ฉากทดสอบที่กำหนดผลได้ (`ReviewScenarios.vbs` / `--scenario <id>`)

ใช้เอนจิน กติกา และ HUD จริงทุกประการ (ไม่มีปุ่ม debug ในเกมปกติ):

| Scenario ID | เปิดทดสอบเรื่อง |
|---|---|
| `reward-rarities-queue` | การ์ดคว่ำ 3 ใบเปิดทีละใบ ครบ 4 rarity (Normal/Rare/Epic/Legendary + burst) + คิวหลายเลเวล (Level 2 → Level 3) |
| `chests-three-types` | หีบปิดเหมือนกัน 3 ใบ: เปิด Red Equipment, Green Status, Blue Skill แยกจากขอบ rarity การ์ด + Equip เอง |
| `duplicate-surge` | เริ่มด้วย Surge Rank 1 (`+5 ATK`) หน้า Skill Chest เพื่อทดสอบอัปเกรดซ้ำ `+50%` Base แบบครึ่งหน่วยและดูผลในหน้า `E` |
| `pursuit-and-guard` | มอน Pursuer (เดิน 1 ช่อง/2 เทิร์น, ง้าง `! WINDING UP`, หนีหลุด leash 6 ด้วย `W/A/D`) + ยามหน้า Silver Door ไม่เดิน |
| `optional-risk-rooms` | Cursed Chest (Blood `-4 HP` / Arcane `-4 Mana` หน้าต่างยืนยันกระชับ) + Dormant Elite Goblin (`Attack to engage`) + Elite Chest + ทางผ่านออกบันไดโดยไม่แตะความเสี่ยง |
| `map-small` | แผนที่สุ่มขนาด Small (`25×19`, default seed `1001`) |
| `map-medium` | แผนที่สุ่มขนาด Medium (`35×25`, default seed `2002`) |
| `map-large` | แผนที่สุ่มขนาด Large (`45×31`, default seed `3003`) |

ตัวอย่างคำสั่งรันตรงจากโฟลเดอร์ `release/`:

```powershell
.\ReviewScenarios.vbs
.\ReviewScenarios.cmd --scenario optional-risk-rooms
.\ReviewScenarios.cmd --scenario duplicate-surge
.\Play.cmd --seed 2002 --map-size medium
.\Play.cmd --fixed-map
```

## 3. แบบฟอร์มรายงานผล / แจ้งบั๊ก

```text
Phase / Folder : เช่น P7-Release-<commit>
Scenario / Seed: เช่น Normal Play.vbs / optional-risk-rooms / Seed 2002
Decision       : PASS หรือ FAIL
Steps          : ลำดับปุ่ม/การกระทำ
Expected / Actual: ผลที่คาดหวัง vs ผลจริง (+ แนบภาพหรือ launch-error.log ถ้ามี)
```

## 4. เช็กลิสต์ทดสอบด้วยมือ (ยังไม่ได้ทำ — Manual Unperformed)

### การเล่นปกติ (`Play.vbs`)
- [ ] ดับเบิลคลิก `Play.vbs` บนโฟลเดอร์แยกได้ทันทีโดยไม่ต้องติดตั้ง Java; ฟอนต์ Pixelify Sans และตัวเลขอ่านชัดที่ `1024×720`, `1440×900` และ DPI scaling ของเครื่อง
- [ ] คบเพลิง 4 เฟรมต่อกันทุกระยะ/บังผนัง และมอนขยายต่อเนื่องไม่หดกระโดด
- [ ] เปิด Log (`F3`) เห็น `Seed` และขนาดแผนที่ที่หัวหน้าต่างชัดเจน; Restart สร้างรอบสุ่มใหม่สะอาด และ `Q` / `Esc` ทำงานตรงกติกา
- [ ] เล่นเต็มรอบหลาย seed (Small/Medium/Large) จบถึงบันได (`VICTORY`) และลองตาย (`GAME_OVER`) → `R` Restart

### การ์ดรางวัล หีบ และสกิล (`reward-rarities-queue`, `chests-three-types`, `duplicate-surge`)
- [ ] ด้านหลังการ์ด 3 ใบเหมือนกันไม่สปอยล์ rarity; เปิดทีละใบแล้วแสดงสีขาว/ฟ้า/ม่วง/แดง พร้อมเอฟเฟกต์ Legendary แดงเด่น; คิวหลายเลเวลทำงานทีละชุด
- [ ] หีบปิด 3 ประเภทหน้าตาเหมือนกัน; สีเปิดหีบ แดง/เขียว/ฟ้า แยกขาดจากขอบสี rarity การ์ด; อุปกรณ์เข้ากระเป๋าไม่ auto-equip
- [ ] การ์ดสกิลซ้ำอัปเกรด Surge `+50%` Base แสดง Rank/พลังจริงในหน้า `E` และใช้ได้ไม่เสีย WP ซ้ำ

### AI, แมพสุ่ม และห้องเสี่ยง (`pursuit-and-guard`, `optional-risk-rooms`, `map-small`/`medium`/`large`)
- [ ] มอนไล่ตามช้ากว่าผู้เล่น ง้างเตือน `! WINDING UP` ก่อนตี หลุด leash 6 แล้วหยุดอยู่กับที่ไม่ฟื้นเลือด; ยาม Silver/Iron ไม่เดินตาม
- [ ] Minimal Map (`M`) ปรับสเกลอ่านชัดทั้ง `25×19`, `35×25`, `45×31`
- [ ] หน้าต่าง Cursed Chest กระชับอ่านง่ายที่ `1024×720` แสดงค่าก่อน→หลังและคำรับรองชัด; กด Leave เสีย 0 เทิร์น 0 ทรัพยากร; Elite Goblin สงบนิ่งจนกว่าจะโจมตีเอง (`Attack to engage`)

## 5. ตารางติดตามผลทดสอบด้วยมือของผู้ใช้

| เฟส | สถานะตรวจอัตโนมัติ (Codex) | ผลทดสอบด้วยมือของผู้ใช้ |
|---|---|---|
| **0–6** | AUTO_VERIFIED (ดู [EXECUTION_STATUS.md](../EXECUTION_STATUS.md)) | ยังไม่รายงานผลเล่นจริง |
| **7 (Release)** | PENDING Codex `.\Build.ps1 -VerifyAll` | ยังไม่รายงานผลเล่นจริง |
