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
