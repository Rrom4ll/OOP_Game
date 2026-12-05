> อัปเดต 6 ธันวาคม 2026: เอกสารนี้บันทึกข้อเสนอ/เฟส P7 ในอดีต ไม่ใช่ spec ล่าสุด ข้อ Surge-only, จบด่าน F1, rarity 65/25/8/2 และ Rare guarantee ถูกแทนโดย [กติกาปัจจุบัน](GAME_DESIGN.md), [แผน Endless](ENDLESS_PLAN.md) และ [Checklist](CHECKLIST.md) ผู้ใช้อนุมัติให้ทำต่อเนื่อง ไม่ต้องรอ manual gate เดิม แต่ต้องไม่อ้างว่าเล่นด้วยมือผ่านแล้ว
# แผนเฟส 0–7 และผลจริง — OOP_Game

อัปเดต 5 ธันวาคม 2026 สถานะล่าสุดดู [EXECUTION_STATUS.md](EXECUTION_STATUS.md) กติกาปัจจุบันดู [GAME_DESIGN.md](GAME_DESIGN.md) คู่มือเพิ่มเนื้อหาดู [ADDING_CONTENT.md](ADDING_CONTENT.md)

## นโยบายการทำงาน

นโยบายล่าสุด: Codex เขียน/แก้โค้ดได้และใช้ Antigravity ผ่าน `agy.exe` CLI ร่วมด้วย โดยผู้ใช้เลือก Claude; Codex ทำ integration/review/tests/Git/แพ็กชุดเล่น ห้ามใช้การควบคุมจอเพื่อทำงานกับ Antigravity

คำสั่งล่าสุดของผู้ใช้ (5 ธันวาคม 2026) ให้ทำต่อทุกเฟสจนเสร็จ **แทนเกตหยุดรอ PASS รายเฟสเดิม** แต่ละเฟสยังต้องตรวจและ build ผ่านก่อนรวม integration แล้วทำเฟสถัดไป ผลตรวจอัตโนมัติไม่ใช่การยืนยันว่าผู้ใช้เล่นผ่าน เมื่อเฟสสุดท้ายตรวจครบให้รวมและเผยแพร่ `main` ปกติ ห้าม force push

คงคลังไอเทมและสกิลปัจจุบันไว้: `Iron Sword`, `Leather Armor` และ `Surge` ไม่เติมเนื้อหาเพิ่มเพื่อให้ตัวเลือกครบ สกิลซ้ำเป็นการเพิ่มพลัง `+50%` Base ตามกติกา ส่วน pool เฉพาะหีบ (`CHEST_EXCLUSIVE`) เว้นว่างไว้ให้ขยายได้ภายหลัง Relic พักไว้ (deferred) และไม่เพิ่ม shop/save/multiplayer/ชั้นสอง

## ผลจริงรายเฟส (Phases 0–7)

| เฟส | Branch | ผลงานจริงและผลตรวจอัตโนมัติ (Codex) |
|---|---|---|
| 0 | `codex/torch-readability` | **AUTO_VERIFIED** (`531977c`): คบเพลิง 4 เฟรมต่อกันทุกระยะ/บังผนัง — Rule 616 / Swing 318 / Mana 181 + 202 monster frames |
| 1 | `codex/phase01-levelup-cards` | **AUTO_VERIFIED**: การ์ดสถานะ 3 ใบเปิดทีละใบ 4 rarity + Legendary burst + คิวหลายเลเวล — Rule 949 / Swing 336 / Mana 188 / Reward 752 + 202 frames |
| 2 | `codex/phase02-equipment-status-chests` | **AUTO_VERIFIED**: หีบปิดเหมือนกัน, เปิดแดง (Equipment)/เขียว (Status) แยกจาก rarity, ไม่ auto-equip — Rule 950 / Swing 338 / Mana 188 / Reward 754 / Chest 357 + 202 frames |
| 3 | `codex/phase03-skill-pools` | **AUTO_VERIFIED**: สกิลสองสาย, หีบสกิลสีฟ้า 0 WP, ซ้ำ `+50%` Base เก็บเศษครึ่งหน่วย — Rule 950 / Swing 338 / Mana 188 / Reward 755 / Chest 358 / Skill 286 + 202 frames |
| 4 | `codex/phase04-enemy-turns` | **AUTO_VERIFIED**: `worldTurn` เดียว, Pursuer/Guard AI, ง้าง `WINDUP`, ไม่มี `S`, หยุดเมื่อหลุด leash 6 — Rule 969 / Swing 340 / Mana 188 / Reward 755 / Chest 358 / Skill 286 / Enemy 258 + 202 frames (GitHub CI ผ่านทั้งสอง job) |
| 5 | `codex/phase05-random-dungeons` | **AUTO_VERIFIED**: สุ่มผังและขนาด `25×19`/`35×25`/`45×31`, `DungeonValidator`, 1,000 seeds + 10 bot victories — Rule 969 / Swing 340 / Mana 188 / Reward 753 / Chest 358 / Skill 286 / Enemy 258 / Generation 319 + 202 frames (GitHub feature+integration ผ่าน) |
| 6 | `codex/phase06-risk-reward` | **AUTO_VERIFIED** (`d9b7a40`, JAR `8F055A2E...`): Cursed Chests (atomic empty-pool safe, config-driven guarantee), Dormant Elite (`Attack to engage`) + Elite Chest, ข้าม Elite จริงครบ 3 ขนาดและ fallback — ผ่านครบ 10 suites รวม Risk 9,721 + 202 frames |
| 7 | `codex/phase07-release` | **AUTO_VERIFIED — COMPLETE (local + clean source export)**: แก้จุดรวม/JavaDoc, ย่อ Risk modal ให้กระชับ, แสดง Seed ที่หัว Log, แยกตัวเปิด `ReviewScenarios.vbs/.cmd` (8 ฉาก), `Build.ps1 -VerifyAll` fail-fast 11 suites + `FinalIntegrationVerification`, ภาพ explored maps 3 ขนาด, `ADDING_CONTENT.md`, แผนภาพ Mermaid และเอกสารครบชุด |

`codex/roguelike-integration` เป็นสายรวมงานที่ตรวจแล้ว เก็บ branch ทีมเดิมไว้ (`feat/world-view`, `feat/player-combat`) และไม่แตะโปรเจกต์ Unity `OOP223-game`

## ค่าทดลองที่รวมศูนย์ใน Config (ไม่ใช่ตัวเลขที่ผู้ใช้ล็อก)

- **Reward/Level (`RewardConfig`):** อัตโนมัติ `+1 Max HP`, `+1 Max Mana`, `+1 WP`, `+0 ATK`, ไม่เติม HP/Mana ฟรี; rarity ธรรมดา `65/25/8/2`; หีบ `34/33/33`
- **AI (`EnemyAiConfig`):** ตรวจจับ `4` ช่อง, leash `6` ช่องจากจุดเกิด, เดิน `1` ช่องต่อ `2` เทิร์น, ง้าง `>= 1` เทิร์น
- **Map (`DungeonSizePreset` / `DungeonGenerationConfig`):** `25×19` (`30`), `35×25` (`45`), `45×31` (`25`), maxRetries `24`
- **Risk (`RiskRewardConfig`):** Elite `1.5× HP / 1.4× ATK / 2.0× EXP / 2.0× WP`; Cursed `-4 HP` (`60`) / `-4 Mana` (`40`); Improved rarity `20/45/25/10` + รับประกัน `1× Rare+`

## แพ็กเกจ Playtest และการทดสอบด้วยมือ

เก็บทุกแพ็กเกจแยกที่ `C:/Users/jemss/Documents/OOP-Game-Playtests/` ไม่เขียนทับรุ่นเก่า แต่ละชุดมี launcher (`Play.vbs`, `Play.cmd`, และรุ่นสุดท้ายมี `ReviewScenarios.vbs`, `ReviewScenarios.cmd`), `runtime/`, `game.jar`, `BUILD-INFO`, `TEST-THIS` และ `RESULT` ดูคู่มือใน [PLAYTEST_GUIDE.md](PLAYTEST_GUIDE.md) — การทดสอบเล่นด้วยมือของผู้ใช้ยังไม่ถือว่าผ่านจนกว่าจะมีรายงานจริง
