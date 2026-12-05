# เช็กลิสต์โปรเจกต์

อัปเดต 5 ธันวาคม 2026 — สถานะของระบบที่อยู่ใน repository ไม่ใช่บันทึกว่าใครเป็นผู้เขียนแต่ละส่วน รุ่นหลักคือ **Swing v2 / Floor 1**

## งานที่ทำแล้ว

- [x] นำ source Swing v2 รุ่นแก้ตัวเลขและมอนหด เข้าโปรเจกต์หลัก `OOP_Game`
- [x] แยก core Java (`dungeon`) ออกจาก GUI/animation (`dungeon.swing`)
- [x] ด่านแรกคงที่ 35×25 เริ่มมือเปล่า มีทางเดิน ของ กุญแจ ประตู และบันไดจบด่าน
- [x] เดิน/หันด้วย W/A/D ได้ทันที ไม่ต้อง Enter
- [x] เก็บของเข้า inventory; Equip/Use ด้วยมือ และไม่บวกโบนัสอุปกรณ์ซ้ำ
- [x] กุญแจ Copper → Silver → Iron ถูกใช้เปิดประตูที่ตรงชนิด
- [x] มอนอยู่กับที่ โจมตี/สวนหนึ่งครั้งต่อ action; ศัตรูตายไม่สวน และรับ EXP ได้ครั้งเดียว
- [x] HP, เกราะ, ยา, EXP/Level, แพ้/ชนะ และเริ่มใหม่
- [x] ฉาก First Person ASCII มีระยะลึก การบังกัน และกล้องขยับต่อเนื่องระหว่างช่อง
- [x] ภาพฟัน โดนตี สวน ตาย ตัวเลขความเสียหาย และจังหวะ Game Over/VICTORY
- [x] มอนใช้ art หลักชุดเดียว ขยายตามระยะต่อเนื่อง แก้การหดเมื่อเข้าใกล้
- [x] คบเพลิงรุ่นแก้ใน branch codex/torch-readability (531977c): ไฟ/หัวพันผ้า/ด้ามไม้/ขายึดต่อกัน — ยังรอผู้ใช้ทดสอบและยังไม่รวม main
- [x] ตัวอักษร Pixelify Sans; ช่วงตัวเลขใช้ monospace ตัวหนาที่อ่านง่ายกว่า
- [x] HUD เรียง HP แดง / Mana ขาว / Level-EXP / อุปกรณ์; มุมขวาบนมี Skill E / Inventory I / Map M / Log F3
- [x] Mana เริ่ม 10/10 โจมตีปกติฟื้น 2, Level up เพิ่ม Max Mana 2 และฟื้น 5, Mana Potion มีค่าฟื้นตามขวด
- [x] WP จากมอน/Level up และ Surge ที่ Level 2 เรียน 3 WP ใช้ 5 Mana เพิ่ม ATK +5 ครั้งถัดไป
- [x] หน้า Skill แยก Active/Locked แสดงเฉพาะ Level ที่ถึง และ `[NEW]` คงอยู่จนเลือก Detail
- [x] เอา F1 Help, J Log, คำบอกเดิน/หันที่ HUD และองค์ประกอบ map ส่วนเกินออก
- [x] Map เหลือชื่อชั้น พื้นที่ที่สำรวจแล้ว และตำแหน่ง/ทิศผู้เล่น
- [x] Build JAR พร้อม font/license และ portable Windows runtime/launchers
- [x] เก็บ runtime, build, JAR, ZIP และ log ออกจาก Git
- [x] เพิ่ม GitHub Actions ให้ build/test ด้วย JDK 21 บน Windows
- [x] เปลี่ยนเอกสารและ API starter เก่าให้ตรงกับ implementation; ลบตัวอย่าง Terminal ที่ขัดกับหน้าจอหลัก

## ผลตรวจอัตโนมัติ

รัน `Build.ps1` บน Windows ด้วย JDK 27 และ target Java 21:

- [x] RuleVerifier ผ่าน 616 checks: กติกาและสถานะเกม
- [x] SwingVerification ผ่าน 318 checks: ปุ่ม overlay animation/reset และเส้นทางชนะด้วยคำสั่งปกติ
- [x] ManaSkillVerification ผ่าน 181 checks: Mana/WP/Surge, เงื่อนไขเรียน/ใช้, ปุ่ม E/เมาส์, NEW และจังหวะ HUD
- [x] MonsterVisualVerifier ผ่าน 202 approach frames: ขนาดตกสูงสุด 0 px และ abrupt shrink 0 ครั้ง
- [x] Build จากสำเนาไฟล์ใน Git index ที่ไม่มี build/runtime เดิม ผ่านทั้งสามชุดตรวจ แม้เรียกจากคนละ working directory
- [x] เส้นทางชนะอยู่ใน `test/data/win-route.txt`; ถ้าไฟล์นี้หายชุดตรวจต้องล้มเหลว

ผลอัตโนมัติไม่แทนการประเมินภาพและความสนุกด้วยคน ผล GitHub Actions ของแต่ละ commit ดูที่แท็บ Actions ไม่ติ๊กว่าผ่านล่วงหน้า

## งานถัดไป

แผนปฏิบัติงาน: [PHASE_PLAN](PHASE_PLAN.md) · วิธีให้ผู้ใช้ทดสอบ: [PLAYTEST_GUIDE](PLAYTEST_GUIDE.md)

| เฟส | งาน | สถานะ |
|---|---|---|
| 0 | คบเพลิงและ regression เดิม | WAITING_FOR_USER_TEST — ชุด P0-Torch-531977c พร้อมแล้ว |
| 1 | การ์ดเลเวลอัป | NOT_STARTED |
| 2 | หีบอุปกรณ์/สถานะ | NOT_STARTED |
| 3 | สกิลสอง pool / หีบสกิล / สกิลซ้ำ | NOT_STARTED |
| 4 | มอนไล่ตามและยาม | NOT_STARTED |
| 5 | แมพสุ่มผัง/ขนาดและการวางของ | NOT_STARTED |
| 6 | ห้องเสี่ยงแลกรางวัล/สมดุล | NOT_STARTED |
| 7 | ตรวจรวมและเตรียมส่ง | NOT_STARTED |

ไม่เริ่มเฟสถัดไปจนผู้ใช้แจ้งว่าเฟสที่ส่งทดสอบผ่าน ทุกงานโค้ดใช้ Antigravity CLI และ Codex ตรวจ/แพ็ก การมี branch ยังไม่แปลว่าฟีเจอร์เสร็จ

กติกาโร้คไลค์/มอนไล่ตามที่กำลังคุย แยกไว้ใน [ROGUELIKE_PROPOSAL](ROGUELIKE_PROPOSAL.md) ยังไม่ใช่ความสามารถที่ทำแล้ว

ร่างการ์ดเลเวลอัป หีบสามประเภท สกิลสองสาย และแมพสุ่มทั้งผัง/ขนาด ดู [REWARD_SYSTEM_PROPOSAL](REWARD_SYSTEM_PROPOSAL.md); Relic ประจำรอบ defer

- [ ] James และ Jezz เล่นรุ่นที่รวมใน main ตั้งแต่เริ่มจนจบด่าน และจดปัญหาที่ทำซ้ำได้
- [ ] ตรวจตัวเลข/การอ่านฉากจริงบนจอสมาชิกและ Windows scaling ที่ใช้ โดยเฉพาะ 1024×720 กับหน้าต่างใหญ่
- [ ] ประเมินความชัดของทางแยก มอน ประตู และไอเทม; ปรับตามการเล่นจริง
- [ ] ตรวจความยาก ตำแหน่งยา และความเข้าใจว่าต้อง Equip หลังเก็บอาวุธ
- [ ] ทำ class/sequence diagram และให้สมาชิกอธิบายส่วนที่รับผิดชอบตามโค้ดจริง
- [ ] เทียบ rubric วิชา/ข้อกำหนดอาจารย์เรื่อง GUI และจำนวนชั้น แล้วตัดสินใจว่าต้องเพิ่มชั้นสองหรือไม่

## ยังไม่ได้ทำ / ไม่อยู่ในรอบนี้

ชั้นสองที่เล่นได้, save/load, ร้านค้า/เงิน, มอนเดินไล่, ด่านสุ่ม และ multiplayer ยังไม่มี ห้ามระบุว่าเสร็จจากการมีปุ่ม บันได หรือภาพ reference ระบบ Skill ปัจจุบันมี Surge หนึ่งสกิล

รายละเอียดกติกา: [GAME_DESIGN](GAME_DESIGN.md) · เหตุผลเปลี่ยนแผน: [PLAN_CHANGES](PLAN_CHANGES.md) · งานสมาชิก: [James](A_James.md) / [Jezz](B_Jezz.md)
