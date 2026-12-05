# ปรับความอ่านง่ายของชื่อ — 6 ธันวาคม 2026

ต่อจาก P11 บน codex/skill-inventory-ui: เนื้อชื่อไอเทมสว่างทึบทุก rarity ขอบ Normal มืดและขอบแรร์ลดความเด่น ใช้ glyph outline บางสี่ด้านโดยไม่วาดสี่เหลี่ยมหรือทำตัวอักษรกลวง พร้อม clip และคืน Graphics state หลังวาด

Antigravity Claude CLI authored painter method; Codex reviewed/fixed regular-font sizing and inspected actual 1024/1440 previews. ใช้ชุดตรวจเดิมทั้ง 16 ไม่มี test ใหม่ที่จำลองวิธีวาด ผล commit/JAR และเสียงอยู่ BUILD-INFO / AUDIO-SMOKE ใน packet ใหม่; ความอ่านง่ายบนจอผู้ใช้ยังรอผลทดสอบ

---

# รอบสกิล / กระเป๋า / Esc หีบ — 6 ธันวาคม 2026

Feature branch codex/skill-inventory-ui ต่อจาก main 2ecd7fb ระบบใหม่และข้อตกลงดู GAME_DESIGN / ENDLESS_PLAN; ผลสุดท้ายของ commit และ JAR ดู BUILD-INFO ใน packet

เพิ่มชุดตรวจที่ 16 InventoryCapacityVerification พร้อม SkillInventoryUiVerification: ตรวจ 3/3/5, stack 3, atomic replace, discard confirmation, key/equipped exemptions, no-ceiling capacity cards/persistence/reset, Esc reward behavior, curse payment once, consumed chest removal/passable tile และ hotkeys/status ที่ใช้จริง ภาพตรวจ 1024/1440 อยู่ build/skill-inventory-previews

Antigravity Claude CLI ทำงานได้ในรอบนี้และ authored SkillStatusView / InventoryPolicy รวมทั้ง review การกลับมารับหีบ; มี regression ตรวจเสียชีวิตในเทิร์นรับของพร้อมคิวเลเวลค้าง; Codex integrate/review/tests/docs/Git/package ไม่มีการคุมจอ การทดสอบอัตโนมัติและ CI ไม่แทนการยอมรับความสวย/สมดุลจากผู้ใช้

---

## ประวัติก่อน iteration นี้

# ภาพไอเทม / ขนาดแมพ / Seed — 6 ธันวาคม 2026

งานต่อบน codex/endless-progression หลังรวมเสียงของเพื่อนที่ 9349830; main ยังให้ผู้ใช้อัปเดตเอง

- ภาพต้นฉบับ 16 แบบอิง artId ทั้งพื้นโลก/Inventory/การ์ดที่เปิดแล้ว และอาวุธถือ 5 แบบไม่เปลี่ยนเป็นดาบขณะตี
- F1–2 17×13, F3–4 25×19, F5–8 35×25, F9+ 45×31; ผังยังสุ่ม คง override ทดสอบขนาดเดิม
- Seed รหัส 8 ตัวในทุกจุดที่ผู้เล่นเห็น เล่นซ้ำด้วย CLI หรือ ReviewScenarios; ดูขอบเขตการ normalize ตัวเลขเก่าใน GAME_DESIGN
- ผ่าน 15 suites ในรอบตรวจรวม รวม ItemArtSeedSizeVerification 24,544 checks, 3,000 floor samples, 10,000 code round trips, ภาพจริง 1024/1440 และ bot คำสั่งจริงสิบชั้นแบบ progressive เพิ่มจากสาม preset
- การส่งมอบอิงผล build จาก source commit สุดท้ายใน BUILD-INFO.json; ผลเสียงอุปกรณ์จริงแยก AUDIO-SMOKE.json
- Antigravity Claude CLI ใช้ไม่ได้ในรอบนี้: log แจ้งยังไม่ล็อกอินแล้วหมดเวลา; Codex ทำงานต่อ ไม่อ้างว่ามีโค้ดจาก Claude
- Manual user playtest/ความสวย/สมดุลชั้นต้น: **ยังรอผลผู้ใช้** ภาพอัตโนมัติไม่เท่ากับเล่นผ่าน

---

## ประวัติก่อนเปลี่ยนภาพและขนาด

# รวมเสียงเข้า Endless — 6 ธันวาคม 2026

นำเสียงที่เพื่อน push บน main 4eab0cf เข้า codex/endless-progression ตามคำสั่งผู้ใช้ main ให้ผู้ใช้อัปเดตเอง ไม่มี force push หรือแก้ branch เพื่อน

แก้ README/GameController conflicts โดยคงสกิล 1–4, Global E toggle, Pause Mute/volume และ SoundManager เดิม เพิ่ม ActionSoundPolicy สำหรับ magic/bomb/poison/Cleave side kills และ floor transition

ผลตรวจเฉพาะรวมเสียง: AudioIntegrationVerification 119 checks และ SwingVerification 379 ผ่าน; เปิดอุปกรณ์เสียงจริง/ส่ง playback/mute-volume/restart/shutdown ผ่าน CLI แล้ว ชุดตรวจรวมใหม่เป็น 14 suites โดยผลของ commit และ JAR ที่ส่งจริงอยู่ BUILD-INFO.json / AUDIO-SMOKE.json คุณภาพเสียงจากการฟังของผู้ใช้ยังไม่ถือว่าผ่าน

---

## ประวัติ release candidate ก่อนรวมเสียง
# รุ่นปัจจุบัน — Endless progression (6 ธันวาคม 2026)

งานอยู่ `codex/endless-progression`, ฐาน main `5902692` และแยกจาก audio ของเพื่อน ผลรอบล่าสุดผ่าน 13 suites รวมชุดเดิม 11 และ RarityCurveVerification / EndlessProgressionVerification (6,056 checks ณ จุดตรวจนี้)

- rarity: curve/bounds/determinism และ 30,000 singleton offers ตรวจว่าไม่แอบ reroll ยก rarity
- floors: corpus เพิ่ม 1,050 transformed floors และ bot คำสั่งจริงสิบชั้น × Small/Medium/Large
- same Player, no free heal/refill, key cleanup, death/reset, skills/slots/duplicates, effects/cooldowns/roles/gear/consumables และ GUI spell feedback
- ภาพ Swing จริงหน้า Skills 1024/1440/1920, silhouette บทบาทใหม่ และ floor11 อยู่ `build/endless-previews`
- ผลตรวจเดิม geometry bot ยังผ่านด้วย focused fixture; botสิบชั้นใช้ test stats สูงเพื่อตรวจเส้นทาง ไม่อ้างว่า balance ผ่าน
- Antigravity Claude ผ่าน CLI ช่วย architecture/combat review และเขียน SkillLoadout กับ rarity regression; Codex integrate/review/tests/Git/package ไม่มีคุมจอ
- Manual user playtest และสมดุลหลายชั้น: **ยังไม่ได้รับผล** ใช้ [คู่มือทดสอบ](PLAYTEST_GUIDE.md) / RESULT.txt

ดู source commit, JAR hash และรายชื่อ suites ของ packet จริงใน BUILD-INFO.json; อย่าใช้ hash ของ P7 ด้านล่างแทนรุ่นใหม่ [กติกาปัจจุบัน](GAME_DESIGN.md) / [เช็กลิสต์](CHECKLIST.md)

---

## ประวัติ Phases 0–7 ก่อน Endless (5 ธันวาคม 2026)

ส่วนต่อไปเป็นผลตรวจ ณ รุ่นเก่า ไม่ใช่ pool/กติกาปัจจุบัน
# สถานะพัฒนาต่อเนื่อง (Phases 0–7)

คำสั่งล่าสุด 5 ธันวาคม 2026: ผู้ใช้ให้ทำทุกเฟสต่อเนื่องจนเสร็จ ไม่ต้องหยุดรอทดสอบทีละเฟส กติกานี้แทน gate เดิมใน PHASE_PLAN/PLAYTEST_GUIDE แต่ไม่ถือว่าผู้ใช้ทดสอบเล่นด้วยมือผ่านแล้ว

นโยบายล่าสุด 5 ธันวาคม 2026: Codex เขียนและแก้โค้ดได้โดยตรงร่วมกับ Antigravity CLI ซึ่งผู้ใช้เลือก Claude; ยังห้ามคุมจอ Codex รับผิดชอบ review/tests/Git/แพ็กชุดเล่น (เฟส 0–6 เขียนผ่าน Antigravity และเฟส 7 เก็บงานร่วมกัน)

คงคลังไอเทมและสกิลปัจจุบัน (`Iron Sword`, `Leather Armor`, `Surge`, `CHEST_EXCLUSIVE` ว่างพร้อมขยาย) ไม่สร้างเนื้อหาเพิ่มเพื่อให้เต็มสามตัวเลือก สกิลซ้ำอัปครึ่ง Base ตามกติกา และพัก Relic ไว้

| เฟส | สถานะ | ผลตรวจอัตโนมัติ (Codex) |
|---|---|---|
| 0 คบเพลิง | AUTO_VERIFIED | รวม integration แล้ว (`531977c`) — Rule 616 / Swing 318 / Mana 181 + 202 frames; manual user test ยังไม่ยืนยัน |
| 1 การ์ดเลเวล | AUTO_VERIFIED | Rule 949 / Swing 336 / Mana 188 / Reward 752 + 202 frames |
| 2 หีบอุปกรณ์/สถานะ | AUTO_VERIFIED | Rule 950 / Swing 338 / Mana 188 / Reward 754 / Chest 357 + 202 frames |
| 3 สกิลสอง pool / หีบสกิล / ซ้ำ | AUTO_VERIFIED | Rule 950 / Swing 338 / Mana 188 / Reward 755 / Chest 358 / Skill 286 + 202 frames |
| 4 มอนตามเทิร์น | AUTO_VERIFIED | Rule 969 / Swing 340 / Mana 188 / Reward 755 / Chest 358 / Skill 286 / Enemy 258 + 202 frames (GitHub CI ผ่านทั้ง 2 job) |
| 5 แมพสุ่ม | AUTO_VERIFIED | Rule 969 / Swing 340 / Mana 188 / Reward 753 / Chest 358 / Skill 286 / Enemy 258 / Generation 319 + 202 frames + 1,000 seeds + 10 bot victories (GitHub feature+integration ผ่าน) |
| 6 ห้องเสี่ยง/สมดุล | AUTO_VERIFIED | (`d9b7a40`, JAR `8F055A2E84B30F38899D84EB60FE9CEC63800A33A267E7D94EAA62BB0E2750D0`) — ผ่านครบ 10 suites: Rule 969 / Swing 340 / Mana 188 / Reward 753 / Chest 358 / Skill 286 / Enemy 258 / Generation 319 / Risk 9,721 + 202 frames (ข้าม Elite จริงทั้ง 3 ขนาดและ fallback; pool ว่างไม่หักค่า) |
| 7 ตรวจรวม/ส่งงาน | AUTO_VERIFIED — COMPLETE | ผ่านครบ 11 suites: FinalIntegration 504 รวม duplicate headline/no-mutation/claim-log และ Map pixel equality; คงผล Rule969/Swing340/Mana188/Reward753/Chest358/Skill286/Enemy258/Generation319/Risk9721 + 202 frames; ภาพจริงและตัวเปิดตรวจแล้ว; clean staged-source export build ผ่านครบ 11 suites เช่นกัน |

ค่าที่ผู้ใช้ยังไม่ได้ล็อกใช้ค่าเริ่มต้นที่ปรับได้รวมศูนย์ไว้ในคลาส config (`RewardConfig`, `RiskRewardConfig`, `EnemyAiConfig`, `DungeonGenerationConfig`, `DungeonSizePreset`) และระบุว่าเป็นค่าทดลอง ไม่อ้างว่าเป็นค่าที่ผู้ใช้เลือกเอง

ตรวจร่วมกับ Antigravity Claude Sonnet 5.5 ผ่าน CLI ตามคำสั่งล่าสุด: รีวิว half-unit headline และความเท่ากันของภาพ Map; Codex เก็บโค้ด/ทดสอบ/เอกสารท้ายเฟส ไม่มีการคุมจอ

ลดข้อความหน้าการ์ดตาม feedback: เอา Equip vs/กล่องเปรียบเทียบ/หมวดซ้ำ/คำแนะนำซ้ำออก การ์ดอุปกรณ์เหลือระดับ ชื่อ ภาพ ATK/DEF และปุ่มเลือก แยกพื้นที่ภาพกับสถิติไม่ให้ทับกัน
