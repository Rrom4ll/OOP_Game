# Project brief — The Sunken Ward

อัปเดต 6 ธันวาคม 2026 รุ่นงานใหม่เป็น Java Swing endless roguelike มุมมอง first-person ASCII ตาม [กติกาปัจจุบัน](GAME_DESIGN.md) พัฒนาต่อจาก P7 `5902692`

ผู้เล่นสำรวจดันเจี้ยนสุ่มและจัดบิลด์จากการ์ดเลเวล/หีบ เลือกความเสี่ยงจาก Elite และหีบต้องสาป ลงชั้นต่อไปจนตายแล้วเริ่มรอบใหม่ ไม่มีพลังถาวรหลังตาย

F1 ไม่มีล็อก/กุญแจ; F2–F4 ค่อยเพิ่ม prefix Copper→Silver→Iron ชั้นถัดไปใช้สามชนิดเดิมและไต่ความยาก โอกาสของหายากขึ้นกับเลเวลตอนรับ offer ดองหีบได้ตามกลยุทธ์ ไม่มีบทลงโทษและไม่มี rarity snapshot ตอนเข้าชั้น

## หลักวิชา

Core เป็น Java มาตรฐาน แยก encapsulated state, inheritance ของ Item/Skill, polymorphic reward/AI, factories และ interfaces ออกจาก Swing ที่รับปุ่ม/วาดภาพ/animation ดู [ตัวอย่าง OOP](COURSE_SCOPE.md) และ [แผนภาพ](PROJECT_PLAN.md) ยังต้องตรวจ rubric อาจารย์จริงก่อนส่ง ไม่อ้างว่ารับรองรายวิชาแล้ว

## ของที่เล่นได้

- ผัง/ขนาดสุ่มทุกชั้น 25×19,35×25,45×31 และ persistent run state
- การ์ดสามใบเปิดทีละใบ, rarity curve, หีบสามประเภท, status/recovery/skill-slot cards
- Regular skill offers + WP, chest union เรียนฟรี, exact half-base duplicates, equipped slots เริ่มหนึ่งสูงสุดสี่
- สกิลหกแบบ, gear แปดแบบ, iLv/Mana tradeoffs, HP/Mana/Antidote/Bomb
- มอนหลายบทบาทมี windup/leash, พิษ/ตรึง/หลบช่องร่าย, ยามประตู stationary
- ฉาก ASCII, pixel text/ตัวเลขอ่านชัด, Minimal HUD/Map, hit/death feedback
- Normal Play และ review launcher แยก; tactical-loadout ทดลองเนื้อหาใหม่ได้ทันที

## สถานะส่งมอบ

[Checklist](CHECKLIST.md) / [ผลตรวจ](EXECUTION_STATUS.md) / [คู่มือทดสอบ](PLAYTEST_GUIDE.md) แยก automated checks กับ user playtest

ใช้ `codex/endless-progression` ใน worktree แยก รักษา main และ branch ของเพื่อน โดยเฉพาะ `feat/dark-fantasy-audio` โดยรวมรุ่นที่ตรวจแล้วจาก main 4eab0cf เข้า Endless ตามคำสั่งผู้ใช้ และให้ผู้ใช้อัปเดต main เอง Relic/save/shop/multiplayer ยังพักไว้