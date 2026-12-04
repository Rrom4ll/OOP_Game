# ขอบเขตวิชาและตัวอย่าง OOP จากโค้ดจริง

โปรเจกต์หลักใช้ Java ปกติสำหรับกติกา และ Java Swing/Java2D สำหรับหน้าต่าง ปุ่ม ภาพ และ animation ไม่มี game engine หรือ dependency เกมภายนอก Build target Java 21

เอกสารนี้ชี้หลักฐานใน source ไม่ใช่การรับรองว่าตรง rubric อาจารย์ทุกข้อ ทีมยังต้องเทียบโจทย์จริง เรื่อง GUI จำนวนชั้น และรูปแบบการส่งงานอยู่ใน [CHECKLIST](CHECKLIST.md)

## หลัก OOP ที่มีในระบบ

| หลักการ | ตัวอย่างที่อธิบายจาก source ได้ |
|---|---|
| Class/Object | Game สร้าง Player, DungeonMap, Enemy, Door และ Item instances |
| Encapsulation | Player/Enemy เก็บ HP และสถานะใน private fields เปิดการเปลี่ยนผ่านเมธอด; getInventory คืนมุมมองอ่านอย่างเดียว |
| Inheritance | Weapon, Armor, Potion, KeyItem extends abstract Item |
| Abstraction | Item กำหนด getSummary() และ useFromInventory(Player) โดยไม่รู้รายละเอียดของชนิดย่อย |
| Polymorphism | Game ใช้ Item จาก inventory แล้วเรียก useFromInventory(); subclass ตัดสินใจ Equip/Heal/แจ้งเงื่อนไขตามชนิด |
| Composition | Player มี inventory และอุปกรณ์; Game มี Player กับ DungeonMap; Controller มี Game และ Animator |
| แยกหน้าที่ | core คำนวณกติกา; controller แปล input; presentation/renderer แสดงผล |

อย่าอ้างว่ามีการตรวจทุกเงื่อนไขใน setter: การเลือกของ/ตรวจทางเดินอยู่ใน Game/Item/UI ตามหน้าที่ หากใช้ Player API ตรงจากระบบใหม่ต้องทบทวน validation เพิ่ม

## ลำดับที่ควรอธิบายหน้าห้อง

**ใช้ของ:** ผู้เล่นเลือกช่อง → Game.handleCommand → Item.useFromInventory(Player) → Weapon/Armor สวมอุปกรณ์ หรือ Potion ฟื้น HP และถูกนำออกเมื่อใช้สำเร็จ → UI อ่านสถานะใหม่

**โจมตี:** W เมื่อมี Enemy อยู่ช่องหน้า → Game.resolveCombat → Enemy.takeDamage(Player.getAttack) → ถ้าตาย claimExpReward ครั้งเดียวและ Player.gainExp; ถ้ายังมีชีวิต Player.takeDamage จาก ATK ศัตรูหัก DEF → GUI นำผลก่อน/หลังไปแสดงเป็นจังหวะ ไม่คำนวณ damage ใหม่

**ประตู:** ตรวจชนิด KeyItem → เปิด Door และใช้กุญแจ → ผู้เล่นยังอยู่ช่องเดิม → W ถัดไปจึงเดินผ่าน

## ภาษาและ API ที่ใช้

- constructor, private fields, inheritance, abstract/override, enum Direction/GameMode/OverlayMode
- arrays สำหรับ map, ArrayList/List สำหรับ inventory/log, เงื่อนไข/loop และ Math สำหรับระยะ/สูตร
- Swing JFrame/JPanel, key bindings, javax.swing.Timer และ Graphics2D ใน JDK
- BufferedImage/Font สำหรับ glyph texture และฟอนต์ resource; มี record ภายใน SceneRenderer เป็น key ของ cache ที่จำกัดขนาด
- PowerShell ใช้ build/package/test เท่านั้น ไม่ใช่กติกาเกม
- Pixelify Sans เป็น font asset ภายใต้ SIL OFL ไม่ใช่ game framework ต้องเก็บ license ไว้กับการแจก

ส่วนภาพ/Timer/projection/cache มากกว่าตัวอย่าง Java ขั้นต้น สมาชิกควรอ่านและอธิบายส่วนที่นำเสนอได้ หากขอบเขตวิชาต้องการลดรายละเอียด ให้ลดฝั่ง presentation โดยรักษา core ที่ทดสอบแล้ว และบันทึกการตัดสินใจ

## ผลส่งมอบปัจจุบัน

ด่านแรก 35×25 เล่นจบได้พร้อม inventory/combat/EXP/ประตู/แพ้ชนะและเริ่มใหม่ บันไดเป็นจุดชนะของต้นแบบ ยังไม่มีชั้นสองที่เล่นได้ การทดสอบอัตโนมัติและเส้นทางชนะอยู่ใน test/ รายละเอียดการตรวจอยู่ใน [CHECKLIST](CHECKLIST.md)

แผน/API: [PROJECT_PLAN](PROJECT_PLAN.md) · กติกา: [GAME_DESIGN](GAME_DESIGN.md) · การเปลี่ยนขอบเขต: [PLAN_CHANGES](PLAN_CHANGES.md)
