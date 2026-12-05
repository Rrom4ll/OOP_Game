> Historical P7 snapshot — superseded by [current rules](../GAME_DESIGN.md).

# เช็กลิสต์โปรเจกต์

อัปเดต 5 ธันวาคม 2026 — สถานะของระบบที่อยู่ใน repository (ไม่ใช่บันทึกว่าใครเป็นผู้เขียนแต่ละไฟล์) รุ่นหลักคือ **Swing v2 — Floor 1: The Sunken Ward**

> **หมายเหตุการแยกสถานะ:** แยกส่วนที่ **พัฒนาและตรวจอัตโนมัติแล้ว (AUTO_VERIFIED)** ออกจากส่วนที่ **ตรวจรวมแล้ว (Phase 7)** และ **การทดสอบเล่นด้วยมือของผู้ใช้/ทีม (ยังไม่ได้ทำ)** อย่างชัดเจน

## 1. งานที่พัฒนาเสร็จและผ่านการตรวจอัตโนมัติแล้ว (Phases 0–6)

- [x] แยก Core Java (`dungeon`) ไร้ Swing dependency ออกจาก GUI/Animation (`dungeon.swing`) และคง Terminal fallback (`dungeon.Main`)
- [x] ฉาก First-Person ASCII, คบเพลิง 4 เฟรมต่อกันทุกชิ้น (`WallTorch`), มอนขยายต่อเนื่องตามระยะ (`MonsterVisualVerifier` 202 frames, 0 abrupt shrink)
- [x] ตัวอักษร Pixelify Sans + ตัวเลข monospace ตัวหนา (`UiTheme.drawText`), HUD กระชับ (HP/Mana/Level-EXP/อุปกรณ์), มุมขวาบน `Skill [E] [I] Inventory [M] Map [F3] Log` (ไม่มี F1 Help / J Log / debug HUD)
- [x] **Phase 1 — การ์ดเลเวลอัป:** โบนัสอัตโนมัติขนาดเล็ก (`+1 Max HP`, `+1 Max Mana`, `+1 WP`, `+0 ATK`), การ์ดคว่ำ 3 ใบเปิดทีละใบ, 4 rarity (Normal/Rare/Epic/Legendary + red burst หลังเปิด), คิวหลายเลเวล, ป้องกันรับซ้ำและแยก Base ATK/DEF จากอุปกรณ์
- [x] **Phase 2 — หีบอุปกรณ์/สถานะ:** หีบปิดหน้าตาเหมือนกันทุกประเภท (ไม่สปอยล์), เอฟเฟกต์เปิดสีแดง (Equipment) / เขียว (Status) แยกจากขอบ rarity การ์ด, อุปกรณ์เข้ากระเป๋าไม่ auto-equip (`Iron Sword`, `Leather Armor`)
- [x] **Phase 3 — สกิลสองสาย / หีบสกิล / สกิลซ้ำ:** สายเลเวลสุ่มเข้ารายการเสนอแล้วจ่าย WP เรียน (ปิดเมื่อมีภัยประชิด), หีบสกิลสีฟ้าสุ่มจากทุกสกิลเรียนทันที 0 WP, การ์ดสกิลซ้ำเพิ่ม `+50%` ของ Base ใบที่รับแบบไม่ทบต้นเก็บเศษครึ่งหน่วย (`SkillProgress`), คลังปัจจุบันมีเฉพาะ `Surge` และ pool เฉพาะหีบว่างพร้อมขยาย
- [x] **Phase 4 — เทิร์นโลกเดียวและ AI ศัตรู:** `worldTurn` + `EnemyTurnScheduler`, `W/A/D` กินเทิร์น (ไม่มีปุ่ม `S`), `PursuerBehavior` (ตรวจจับ 4, leash 6, เดิน 1 ช่อง/2 เทิร์น, ง้าง `WINDUP` >= 1 เทิร์น, หยุดตรงจุดหลุดระยะไม่ฟื้นเลือด), `GuardBehavior` เฝ้าประตู Silver/Iron ไม่เดิน, ไม่มี double-turn/double-damage
- [x] **Phase 5 — แมพสุ่มผังและขนาด:** สุ่ม `Small (25×19)` / `Medium (35×25)` / `Large (45×31)` ตาม seed พร้อม `DungeonValidator` ตรวจเส้นทาง `Copper → Silver → Iron → Stairs` (ไม่มี bypass/softlock, จุดเกิดปลอดภัย, ยามผูกกับประตูจริง), คง `--fixed-map` เฉพาะ regression และ `test/data/win-route.txt`, Minimal Map ปรับสเกลครบทั้ง 3 ขนาด
- [x] **Phase 6 — ห้องเสี่ยงแลกรางวัลและสมดุล:** Cursed Chest (`-4 HP` ไม่ถึงตาย / `-4 Mana`) พร้อมหน้าต่างยืนยันก่อนจ่ายและ atomic empty-pool preflight, Dormant Elite Goblin (`Attack to engage`) + Elite Chest ที่ข้ามได้จริงทุกขนาดและ fallback, รางวัลระดับ `IMPROVED` (รับประกัน `Rare+` ตาม config) จากคลังเดิมไม่มี Relic

## 2. งาน Phase 7 ที่พัฒนาและตรวจรวมแล้ว

- [x] แก้ไข JavaDoc ที่ล้าสมัย (`RewardCatalog` ฯลฯ), ปรับหน้าต่าง `Cursed Chest` ให้กระชับตามแนว minimal pixel UI, แสดง Seed/ขนาดแผนที่ที่หัว Log (`F3`) ตลอดรอบ และเสริม scenario reset ให้สร้างโลกและผู้เล่นใหม่สะอาดทุกครั้ง *(build/tests และ review ผ่าน)*
- [x] ตัวเปิดฉากทดสอบแยกต่างหาก (`ReviewScenarios.vbs` / `ReviewScenarios.cmd` / `ReviewScenarioLauncherMain`) ครอบคลุม 8 ฉาก deterministic + รองรับ `--seed` / `--scenario` / `--map-size` / `--list-scenarios` โดยไม่เพิ่ม debug UI ใน `Play.vbs` *(build/tests และ review ผ่าน)*
- [x] `Build.ps1 -VerifyAll` แบบ fail-fast ครบทั้ง 11 suites (ไม่ข้ามเมื่อ fixture/verifier หาย โหลด `game.jar` ก่อน) + `FinalIntegrationVerification` พร้อมภาพ preview หน้าจอหลักและ Minimal Map สำรวจแล้วครบ 3 ขนาด *(build/tests และตรวจภาพผ่าน)*
- [x] คู่มือเพิ่มเนื้อหา (`docs/ADDING_CONTENT.md`), แผนภาพ Mermaid ตามโค้ดจริง และอัปเดตเอกสารโปรเจกต์ทั้งหมด *(ตรวจเอกสารกับ source แล้ว)*

## 3. ผลตรวจอัตโนมัติล่าสุดที่ Codex รันผ่านแล้ว (Phase 7 รวมทั้งหมด)

- [x] `RuleVerifier`: **969** checks
- [x] `SwingVerification`: **340** checks
- [x] `MonsterVisualVerifier`: **202** approach frames (0 abrupt shrinks)
- [x] `ManaSkillVerification`: **188** checks
- [x] `RewardVerification`: **753** checks
- [x] `ChestVerification`: **358** checks
- [x] `SkillPoolVerification`: **286** checks
- [x] `EnemyTurnVerification`: **258** checks
- [x] `DungeonGenerationVerification`: **319** checks + 1,000-seed corpus + 10 engine bot victories
- [x] `RiskRewardVerification`: **9,721** checks (รวมข้าม Elite จริงทั้ง 3 ขนาดและ fallback + empty-pool atomic no-charge)
- [x] `FinalIntegrationVerification`: **504** checks; `Build.ps1 -VerifyAll` ผ่านครบ **11 suites**

## 4. งานทดสอบด้วยมือและงานตรวจของทีม (ยังไม่ได้ทำ — Manual Unperformed)

คำสั่งผู้ใช้ 5 ธันวาคม 2026 อนุญาตให้พัฒนาต่อจนจบเฟส 7 อัตโนมัติ แต่รายการทดสอบด้วยคนด้านล่างยังคงแนะนำและยังไม่ได้ดำเนินการจนกว่าจะมีรายงานจริง:

- [ ] ผู้ใช้ / James / Jezz เปิดเล่นจาก `release\Play.vbs` (รอบสุ่ม) และ `release\ReviewScenarios.vbs` (ฉากทดสอบ) บน Windows จริงโดยไม่ใช้คำสั่ง Java/Git
- [ ] ตรวจความคมชัดของฟอนต์/ตัวเลข, หน้าต่าง Cursed Chest รุ่นกระชับ, แผนที่ทั้ง 3 ขนาด และ DPI scaling บนจอจริง (`1024×720` และหน้าต่างใหญ่)
- [ ] ประเมินความสนุก สมดุล HP/Mana/WP/Elite และจังหวะหนีด้วย `W/A/D` จากการเล่นจริง
- [ ] สมาชิกทีมอ่านโค้ดและแผนภาพ Mermaid ใน `PROJECT_PLAN.md` / `CLASS_REFERENCE.md` เพื่อเตรียมอธิบายส่วนที่รับผิดชอบ
- [ ] เทียบ rubric รายวิชาเรื่องจำนวนชั้นและรายละเอียดการนำเสนอ

## 5. ยังไม่ได้ทำ / เลื่อนไว้ (Out of Scope)

- Relic / ช่อง Relic (ผู้เล่นเลือกพักไว้ — deferred)
- ชั้นสองที่เล่นได้, ระบบเซฟ/โหลด, ร้านค้า/เงิน, Multiplayer
- การเพิ่มไอเทมหรือสกิลใหม่นอกคลังปัจจุบัน (`Iron Sword`, `Leather Armor`, `Surge`) — ดูวิธีขยายภายหลังได้ที่ [ADDING_CONTENT.md](../ADDING_CONTENT.md)

- [x] Clean staged-source export build ผ่านครบ 11 suites; source และ portable release พร้อมเผยแพร่ main ตามนโยบายอัตโนมัติ
