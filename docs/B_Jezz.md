> สถานะ 6 ธันวาคม 2026: รักษาการแบ่งงาน/branch ของทีมตามบันทึกนี้ งานขยายล่าสุดแยกใน codex/endless-progression; audio ของเพื่อนอยู่ feat/dark-fantasy-audio ยังไม่รวม main รายการกติกา/คลัง/ชั้นล่าสุดให้อ้าง [GAME_DESIGN](GAME_DESIGN.md) และ [TEAM_WORKFLOW](TEAM_WORKFLOW.md)
# Jezz — ตัวละคร ไอเทม สกิล และระบบรางวัล/การต่อสู้

ความรับผิดชอบของ B (Jezz) ในรุ่น **Swing v2 — Floor 1: The Sunken Ward**; สถานะด้านล่างระบุว่าระบบมีอยู่ใน repository แล้ว **ไม่ใช่การระบุว่า Jezz เป็นผู้เขียนโค้ดที่พัฒนาผ่าน Antigravity/Codex**

## ส่วนที่ดูแล

| ส่วน | ไฟล์หลักใน `src/dungeon/` |
|---|---|
| สถานะผู้เล่น | `Player.java`: พิกัด/ทิศ, HP/Mana/WP, EXP + โบนัส EXP% + เศษ 1/100, Base ATK/DEF ถาวรในรอบ, อุปกรณ์, กระเป๋า, `SkillProgress` |
| ศัตรู | `Enemy.java`: `id` คงที่, `homeX/homeY`, HP/ATK/EXP/WP (รวมรุ่น `Elite Goblin`), `claimReward()` ครั้งเดียว, สถานะ `dormant`/AI |
| ไอเทม | `Item.java`, `Weapon.java`, `Armor.java`, `Potion.java`, `ManaPotion.java`, `KeyItem.java`, `ItemDefinition.java`, `EquipmentCatalog.java`, `EquipmentSlot.java` |
| สกิล | `Skill.java`, `AttackBoostSkill.java`, `SkillCatalog.java`, `SkillRegistry.java`, `SkillPoolType.java`, `SkillProgress.java`, `PendingSkillEffect.java` |
| รางวัล หีบ และความเสี่ยง | `RewardConfig.java`, `RewardCatalog.java`, `RewardGenerator.java`, `RewardOffer.java`, `RewardDefinition.java`, `RewardCard.java`, `StatusReward*`, `EquipmentReward*`, `SkillReward*`, `Chest.java`, `RiskRewardConfig.java`, `CurseSpec.java`, `RiskPrompt.java` |
| จุดเชื่อมกติกาและชุดตรวจ | review `Game.resolveCombat()` และ `test/RuleVerifier.java`, `test/ManaSkillVerification.java`, `test/RewardVerification.java`, `test/ChestVerification.java`, `test/SkillPoolVerification.java`, `test/RiskRewardVerification.java`, `test/data/win-route.txt` |

ใช้ package `dungeon` และ enum `Direction` ตามโค้ดปัจจุบัน `Player` และ `Enemy` ไม่มีเมธอด `attack()`: `Game.resolveCombat()` ประสานการโจมตีของผู้เล่นก่อน (เรียก `Enemy.takeDamage()`) แล้วเดินเทิร์นศัตรูผ่าน `EnemyTurnScheduler` (ไม่มีการสวน inline ซ้ำซ้อน — ศัตรูแต่ละตัวง้าง `WINDUP` อย่างน้อย 1 เทิร์นและโจมตีได้ไม่เกิน 1 ครั้งต่อ 1 `worldTurn` ผ่าน `Player.takeDamage()`)

## ระบบที่มีแล้วใน Repository (Phases 0–7)

- [x] `Player` HP/Mana/WP/EXP, แยก Base ATK/DEF ถาวรในรอบออกจากโบนัสอาวุธ/เกราะ, เศษ EXP 1/100 และตัวคูณ EXP%
- [x] `Item` inheritance และ polymorphism ผ่าน `getSummary()` / `useFromInventory(Player)` (รวม `ManaPotion` และ `RewardRarity` บนอุปกรณ์)
- [x] Equip/Unequip ไม่บวกซ้ำ, ยา HP/Mana ไม่หายเมื่อเต็ม, กุญแจตรงชนิด, หีบปิดไม่สปอยล์ประเภท
- [x] การเติบโตเมื่อเลเวลอัป: โบนัสอัตโนมัติขนาดเล็ก (`+1 Max HP`, `+1 Max Mana`, `+1 WP`, **+0 ATK อัตโนมัติ**, ไม่เติม current HP/Mana ฟรี) + คิวการ์ดสถานะ 3 ใบเปิดทีละใบ 4 rarity
- [x] สกิลสองสาย (`REGULAR` จ่าย WP เมื่อถูกเสนอตอนเลเวลอัป vs `CHEST_EXCLUSIVE` ว่างพร้อมขยาย), หีบสกิล 0 WP, สกิลซ้ำอัป `+50%` ของ Base ใบที่รับแบบไม่ทบต้นเก็บเศษครึ่งหน่วยใน `SkillProgress`
- [x] ระบบต่อสู้เทิร์นโลกเดียว (`worldTurn`), `Enemy.claimReward()` ครั้งเดียว, Cursed Chest preflight ไม่หักค่าเมื่อ pool ว่าง, และ Dormant Elite Goblin (`Attack to engage`)

## งาน Review ด้วยมือและงานนำเสนอของ Jezz (ยังไม่ได้ทำ — Manual Unperformed)

- [ ] อ่านและอธิบาย constructor, encapsulation, inheritance (`Item`, `Skill`) และ polymorphism (`RewardCard`, `RewardDefinition`, `EnemyBehavior`) จากโค้ดจริงได้
- [ ] ทดลองเล่นจริงด้วย `release\Play.vbs` และ `release\ReviewScenarios.vbs` (ฉาก `reward-rarities-queue`, `chests-three-types`, `duplicate-surge`, `optional-risk-rooms`) เพื่อตรวจการเก็บ/Equip, การ์ดรางวัล, สกิลซ้ำ และคำสาป
- [ ] ประเมินความยากและสมดุล HP/Mana/WP/EXP/DEF/Elite ร่วมกับ James จากการเล่นจริง
- [ ] ทบทวนแผนภาพ Mermaid ใน [PROJECT_PLAN](PROJECT_PLAN.md), [CLASS_REFERENCE](CLASS_REFERENCE.md) และคู่มือเพิ่มเนื้อหา [ADDING_CONTENT](ADDING_CONTENT.md) เพื่อเตรียมนำเสนอ
- [ ] หากขยายคลังไอเทม/สกิลหรือเปิด public API ใหม่ในอนาคต ให้ทบทวน validation และเพิ่ม tests ตาม [ADDING_CONTENT](ADDING_CONTENT.md)

ไม่สร้าง `Player` ชุดใหม่สำหรับ GUI และไม่เพิ่ม `Player.attack()` ตามเอกสาร starter เก่า ใช้ branch `feat/player-combat` แล้ว merge `origin/main` ล่าสุดก่อนทำต่อ ดู [TEAM_WORKFLOW](TEAM_WORKFLOW.md), [GAME_DESIGN](GAME_DESIGN.md), [PROJECT_PLAN](PROJECT_PLAN.md) และ [CHECKLIST](CHECKLIST.md)
