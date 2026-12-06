# Project brief — The Sunken Ward

อัปเดต 6 ธันวาคม 2026 รุ่นงานใหม่เป็น Java Swing endless roguelike มุมมอง first-person ASCII ตาม [กติกาปัจจุบัน](GAME_DESIGN.md)

ผู้เล่นสำรวจดันเจี้ยนสุ่มและจัดบิลด์จากการ์ดเลเวล/หีบ เลือกความเสี่ยงจาก Elite และหีบต้องสาป ลงชั้นต่อไปจนตายแล้วเริ่มรอบใหม่ ไม่มีพลังถาวรหลังตาย

F1 ไม่มีล็อก/กุญแจ; F2–F4 ค่อยเพิ่ม prefix Copper→Silver→Iron ชั้นทั่วไปหลังจากนั้นใช้สามชนิดเดิม ส่วนชั้น 5 เป็นห้อง Warden โอกาสของหายากขึ้นกับเลเวลตอนรับ offer ดองหีบได้ตามกลยุทธ์ ไม่มีบทลงโทษและไม่มี rarity snapshot ตอนเข้าชั้น

## หลักวิชา

Core เป็น Java มาตรฐาน แยก encapsulated state, inheritance ของ Item/Skill, polymorphic reward/AI, factories และ interfaces ออกจาก Swing ที่รับปุ่ม/วาดภาพ/animation ดู [ตัวอย่าง OOP](COURSE_SCOPE.md) และ [แผนภาพ](PROJECT_PLAN.md) ยังต้องตรวจ rubric อาจารย์จริงก่อนส่ง ไม่อ้างว่ารับรองรายวิชาแล้ว

## ของที่เล่นได้

- ผังสุ่มตาม Seed 8 ตัว ขนาดโตตามชั้น และรักษาสถานะข้ามชั้น
- Warden ชั้น 5 อ่านท่าพุ่งจากท่าทางบอส มีเสาแตกและฉากทดลองโดยตรง
- การ์ดสามใบเปิดทีละใบ, rarity curve, หีบสามประเภท, status/recovery/skill-slot cards
- Regular skill offers + WP, chest union เรียนฟรี, exact half-base duplicates, equipped slots เริ่มหนึ่งสูงสุดสี่
- สกิลหกแบบ, gear แปดแบบ, iLv/Mana tradeoffs, HP/Mana/Antidote/Bomb
- มอนหลายบทบาทมี windup/leash, พิษ/ตรึง/หลบช่องร่าย, ยามประตู stationary
- ฉาก ASCII, pixel text/ตัวเลขอ่านชัด, Minimal HUD/Map, hit/death feedback
- พ่อค้าเร่และโต๊ะฟิวชั่นสุ่มในชั้นปกติ ซื้อขายด้วย Gold และฟิวชั่นของคู่ขึ้นหนึ่งขั้น
- Main Menu มี Settings สำหรับเสียง เปิด 13 ฉากทดสอบจากไฟล์ ReviewScenarios.vbs ข้าง game.jar

## สถานะส่งมอบ

[งานวันนี้](CHANGELOG.md) / [Checklist](CHECKLIST.md) / [ผลตรวจ](EXECUTION_STATUS.md) / [คู่มือทดสอบ](PLAYTEST_GUIDE.md) แยก automated checks กับ user playtest
