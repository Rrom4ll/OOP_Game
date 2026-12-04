# Jezz — ตัวละคร ไอเทม และกติกาต่อสู้

ความรับผิดชอบของ B (Jezz) หลังนำ Swing v2 เป็นฐานหลัก; สถานะนี้บอกว่าระบบมีแล้ว ไม่ใช่การระบุว่า Jezz เป็นผู้เขียนทุกไฟล์

## ส่วนที่ดูแล

| ส่วน | ไฟล์ใน src/dungeon/ |
|---|---|
| สถานะผู้เล่น | `Player.java`: พิกัด/ทิศ HP EXP อุปกรณ์ inventory |
| ศัตรู | `Enemy.java`: HP/ATK พิกัดและ EXP ที่รับได้ครั้งเดียว |
| ของ | `Item.java`, `Weapon.java`, `Armor.java`, `Potion.java`, `KeyItem.java` |
| จุดเชื่อมกติกา | review `Game.resolveCombat()` และการใช้ของร่วมกับ James |
| ตรวจสูตร/เงื่อนไข | `test/RuleVerifier.java` และเส้นทางชนะ `test/data/win-route.txt` |

ใช้ package dungeon และ enum Direction ตาม source ปัจจุบัน `Player` และ `Enemy` ไม่มีเมธอด attack: Game ประสานการโจมตีโดยเรียก `Enemy.takeDamage()` และ `Player.takeDamage()` ไม่ผูกสูตรต่อสู้กับ Swing

## ฐานที่มีแล้ว

- [x] Player HP/EXP/Level/ทิศ inventory และอุปกรณ์
- [x] Item inheritance และ polymorphism ผ่าน getSummary/useFromInventory
- [x] Equip ไม่บวกซ้ำ ยาไม่หายเมื่อ HP เต็ม และกุญแจตรงชนิด
- [x] ตี/สวนตาม action ศัตรูตายไม่สวน แจก EXP ครั้งเดียว
- [x] Level เพิ่ม Max HP และ ATK โดยไม่เติม current HP
- [x] ชุดตรวจสูตรและเส้นทางชนะด้วยคำสั่งปกติ

## งาน review / งานต่อไป

- [ ] อ่านและอธิบาย constructor/encapsulation/override ของคลาสที่ดูแลได้
- [ ] เล่นทดสอบการเก็บของ → เปิด I → Equip/Use, เปลี่ยนอุปกรณ์ และใช้ยา
- [ ] ตรวจความยากด้วยมือ รวมถึงจังหวะสวน/ตายและการแสดง HP/EXP ร่วมกับ James
- [ ] ทำ class/sequence diagram ของไอเทมและการต่อสู้ให้ตรงโค้ด
- [ ] หากเปิด public API ให้ระบบใหม่ใช้ ให้ทบทวน ownership/validation และเพิ่ม tests ที่จำเป็นก่อน

ไม่สร้าง Player ชุดใหม่สำหรับ GUI และไม่เพิ่ม Player.attack ตามเอกสาร starter เก่า ใช้ branch `feat/player-combat` แล้ว merge `origin/main` ล่าสุดก่อนทำต่อ ดู [TEAM_WORKFLOW](TEAM_WORKFLOW.md), [GAME_DESIGN](GAME_DESIGN.md), [PROJECT_PLAN](PROJECT_PLAN.md) และ [CHECKLIST](CHECKLIST.md)
